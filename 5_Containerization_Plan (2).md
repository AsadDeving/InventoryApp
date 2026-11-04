# Raqamli Inventar — Containerization Plan (Docker)

03.11.2026

## Short answer

- **Backend, frontend, database and all supporting services** run in Docker containers. One `docker compose up` starts the whole system on any developer's machine, on the test server and in production.
- **Mobile apps cannot run inside containers.** They run on phones and emulators. What *can* be containerized is the **Android build** (and the KMP shared-module tests), so every APK is built the same way in CI.
- **iOS builds cannot be containerized.** Xcode runs only on macOS, and Apple's licence does not allow macOS in Docker on non-Apple hardware. iOS builds run on a macOS CI runner (GitHub Actions `macos-14`, Xcode Cloud, or a Mac mini in the office).
- Mobile developers still use Docker every day: they run the backend stack locally with one command and point their emulator at it.

So containers make merging easier for everyone: all four developers test against the **same** backend, database and mocks, with the same versions, instead of "works on my machine".

## Who owns what

| Part | Owner | Containerized? |
| --- | --- | --- |
| `docker-compose.yml`, Nginx, Postgres, Redis, MinIO, backups | Backend developer | Yes |
| Backend `Dockerfile` | Backend developer | Yes |
| Frontend `Dockerfile` | Frontend developer | Yes |
| Prism mock server (OpenAPI) | Backend developer | Yes |
| Android build image + CI job | KMP developer | Yes (build only) |
| KMP shared tests (JVM/Android targets) | KMP developer | Yes (in the Android build image) |
| iOS build + XCFramework | iOS + KMP developers | No — macOS runner |

## Repository layout (monorepo)

One repository makes merging simplest: one pull request can change the API, the web screen and the mobile client together, and CI checks them all.

```text
raqamli-inventar/
├── backend/                 Spring Boot (Dockerfile here)
├── web/                     Next.js (Dockerfile here)
├── mobile/
│   ├── shared/              KMP module
│   ├── androidApp/
│   └── iosApp/
├── api/
│   └── openapi.yaml         the contract — single source of truth
├── infra/
│   ├── nginx/nginx.conf
│   ├── postgres/init/       extensions (pg_trgm), roles
│   ├── backup/              backup scripts
│   └── android-build/Dockerfile
├── docker-compose.yml       base: all services
├── docker-compose.dev.yml   dev overrides: ports, hot reload, mock server
├── docker-compose.prod.yml  prod overrides: images from registry, TLS, limits
├── .env.example             every variable, no secrets
└── .github/workflows/       CI pipelines (or .gitlab-ci.yml)
```

If the team prefers separate repositories, keep the same `infra/` folder and compose files in a small `infra` repo that pulls the backend and web images by tag.

## Services

| Service | Image | Port (inside) | Purpose |
| --- | --- | --- | --- |
| `nginx` | `nginx:1.27-alpine` | 80 / 443 | Single entry point: `/` → web, `/api` and `/ws` → backend, `/a/{id}` → web public page, TLS in prod |
| `backend` | built from `backend/Dockerfile` | 8080 | Spring Boot API |
| `web` | built from `web/Dockerfile` | 3000 | Next.js |
| `postgres` | `postgres:16` | 5432 | Main database |
| `redis` | `redis:7-alpine` | 6379 | Cache, rate limits, ShedLock |
| `minio` | `minio/minio` | 9000 / 9001 | File storage (photos, PDFs) |
| `mock-api` | `stoplight/prism:5` | 4010 | Mock server from `openapi.yaml` (dev only) |
| `mailpit` | `axllent/mailpit` | 1025 / 8025 | Catches emails in dev so nobody gets real mail (dev only) |
| `backup` | `postgres:16` + cron script | — | Daily dump + hourly WAL to a separate host (prod only) |

Pin exact image versions (for example `postgres:16.4`) in the real files so every machine runs the same thing.

## Backend Dockerfile

Multi-stage: build with the JDK, run on a small JRE image as a non-root user.

```dockerfile
# backend/Dockerfile
FROM gradle:8.10-jdk21 AS build
WORKDIR /src
COPY . .
RUN gradle bootJar --no-daemon -x test

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 1001 app
WORKDIR /app
COPY --from=build /src/build/libs/*.jar app.jar
USER app
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=3s --retries=5 \
  CMD curl -fs http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
```

If the team picks Maven instead of Gradle, the build stage becomes `maven:3.9-eclipse-temurin-21` with `mvn -q package -DskipTests`.

## Frontend Dockerfile

Next.js `standalone` output gives a small image with only what is needed to run. Add `output: 'standalone'` to `next.config.ts`.

```dockerfile
# web/Dockerfile
FROM node:22-alpine AS deps
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci

FROM node:22-alpine AS build
WORKDIR /app
COPY --from=deps /app/node_modules ./node_modules
COPY . .
RUN npm run build

FROM node:22-alpine
WORKDIR /app
ENV NODE_ENV=production
RUN adduser -D -u 1001 app
COPY --from=build /app/.next/standalone ./
COPY --from=build /app/.next/static ./.next/static
COPY --from=build /app/public ./public
USER app
EXPOSE 3000
CMD ["node", "server.js"]
```

## docker-compose.yml (base)

```yaml
services:
  postgres:
    image: postgres:16
    environment:
      POSTGRES_DB: inventory
      POSTGRES_USER: ${DB_USER}
      POSTGRES_PASSWORD: ${DB_PASSWORD}
    volumes:
      - pgdata:/var/lib/postgresql/data
      - ./infra/postgres/init:/docker-entrypoint-initdb.d:ro
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${DB_USER} -d inventory"]
      interval: 5s
      retries: 10

  redis:
    image: redis:7-alpine
    healthcheck:
      test: ["CMD", "redis-cli", "ping"]
      interval: 5s

  minio:
    image: minio/minio
    command: server /data --console-address ":9001"
    environment:
      MINIO_ROOT_USER: ${MINIO_USER}
      MINIO_ROOT_PASSWORD: ${MINIO_PASSWORD}
    volumes:
      - miniodata:/data

  backend:
    build: ./backend
    environment:
      SPRING_PROFILES_ACTIVE: ${SPRING_PROFILE:-dev}
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/inventory
      SPRING_DATASOURCE_USERNAME: ${DB_USER}
      SPRING_DATASOURCE_PASSWORD: ${DB_PASSWORD}
      SPRING_DATA_REDIS_HOST: redis
      STORAGE_ENDPOINT: http://minio:9000
      STORAGE_ACCESS_KEY: ${MINIO_USER}
      STORAGE_SECRET_KEY: ${MINIO_PASSWORD}
      JWT_SECRET: ${JWT_SECRET}
    depends_on:
      postgres: { condition: service_healthy }
      redis: { condition: service_healthy }
      minio: { condition: service_started }

  web:
    build: ./web
    environment:
      API_INTERNAL_URL: http://backend:8080
    depends_on:
      - backend

  nginx:
    image: nginx:1.27-alpine
    volumes:
      - ./infra/nginx/nginx.conf:/etc/nginx/nginx.conf:ro
    ports:
      - "80:80"
    depends_on:
      - web
      - backend

volumes:
  pgdata:
  miniodata:
```

## docker-compose.dev.yml (developer overrides)

```yaml
services:
  postgres:
    ports: ["5432:5432"]        # open in DBeaver / IntelliJ
  minio:
    ports: ["9001:9001"]        # MinIO console
  mock-api:
    image: stoplight/prism:5
    command: mock -h 0.0.0.0 /api/openapi.yaml
    volumes:
      - ./api:/api:ro
    ports: ["4010:4010"]
  mailpit:
    image: axllent/mailpit
    ports: ["8025:8025"]        # see sent emails in the browser
  backend:
    environment:
      SPRING_MAIL_HOST: mailpit
      SPRING_MAIL_PORT: 1025
```

Start everything: `docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --build`

## Nginx routing

```nginx
events {}
http {
  upstream web     { server web:3000; }
  upstream backend { server backend:8080; }

  server {
    listen 80;
    client_max_body_size 20m;            # photos and scans (admin sets the real limit in the app)

    location /api/ { proxy_pass http://backend; proxy_set_header Host $host; proxy_set_header X-Forwarded-For $remote_addr; }
    location /ws   { proxy_pass http://backend; proxy_http_version 1.1; proxy_set_header Upgrade $http_upgrade; proxy_set_header Connection "upgrade"; }
    location /     { proxy_pass http://web; proxy_set_header Host $host; }
  }
}
```

In production add the `443` server block with TLS 1.2+ only (NFT-3.3) and redirect `80` to `443`.

## How each developer uses it

| Developer | Daily command | Connects to |
| --- | --- | --- |
| Backend | `docker compose ... up -d postgres redis minio mailpit`, runs Spring Boot from IntelliJ | `localhost:5432`, `localhost:6379` |
| Frontend | `docker compose ... up -d` (whole stack) or only `mock-api`, runs `npm run dev` | `http://localhost/api` or `http://localhost:4010` |
| KMP / Android | `docker compose ... up -d` | Android emulator: `http://10.0.2.2/api` · real phone on Wi-Fi: `http://<laptop LAN IP>/api` |
| iOS | `docker compose ... up -d` | iOS simulator: `http://localhost/api` · real iPhone: `http://<laptop LAN IP>/api` |

**Mobile notes**

- Android blocks plain HTTP by default. Allow it only in the debug build via `network_security_config.xml` for `10.0.2.2` and the LAN IP.
- iOS needs an App Transport Security exception for the local IP in the Debug configuration only.
- Real phones and the laptop must be on the same Wi-Fi; open port 80 in the Windows firewall.
- Before the real backend exists, point mobile apps at the Prism mock (`:4010`).

## Mobile builds in CI

**Android (containerized).** One image with JDK and the Android SDK, used by CI and by anyone who wants a clean build:

```dockerfile
# infra/android-build/Dockerfile
FROM eclipse-temurin:21-jdk
ENV ANDROID_HOME=/opt/android-sdk
RUN apt-get update && apt-get install -y unzip curl && rm -rf /var/lib/apt/lists/* \
 && mkdir -p $ANDROID_HOME/cmdline-tools \
 && curl -sL https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip -o /tmp/tools.zip \
 && unzip -q /tmp/tools.zip -d $ANDROID_HOME/cmdline-tools && mv $ANDROID_HOME/cmdline-tools/cmdline-tools $ANDROID_HOME/cmdline-tools/latest \
 && yes | $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager --licenses >/dev/null \
 && $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"
ENV PATH=$PATH:$ANDROID_HOME/platform-tools
WORKDIR /src
```

CI runs inside it: `./gradlew :shared:jvmTest :shared:testDebugUnitTest :androidApp:assembleRelease`

**iOS (macOS runner, not Docker).**

- Job runs on `macos-14` (GitHub Actions) or Xcode Cloud.
- Steps: `./gradlew :shared:assembleSharedXCFramework` → publish the Swift package → `xcodebuild test` for the iOS app → archive and upload to TestFlight.
- Signing certificates and the App Store Connect API key are stored as CI secrets.

## CI pipeline (all parts)

Every pull request runs only the jobs for the folders it touches; merges to `main` build images and deploy to the test server.

| Job | Runs on | Trigger | Steps |
| --- | --- | --- | --- |
| `api-contract` | Linux | `api/**` changed | Lint `openapi.yaml` (Spectral); fail on breaking changes vs `main` (oasdiff) |
| `backend` | Linux (Docker) | `backend/**` or `api/**` | Tests with Testcontainers → build image → push `registry/inventory-backend:<git-sha>` |
| `web` | Linux (Docker) | `web/**` or `api/**` | Regenerate API types → lint, Vitest → build image → push `registry/inventory-web:<git-sha>` |
| `android` | Linux, `android-build` image | `mobile/**` or `api/**` | Shared tests → Android tests → APK artifact |
| `ios` | macOS | `mobile/**` or `api/**` | XCFramework → iOS tests → TestFlight on `main` |
| `e2e` | Linux (Docker) | every PR | `docker compose up` full stack → Playwright smoke tests against `http://nginx` |
| `deploy-test` | Linux | merge to `main` | SSH to test server → `docker compose -f docker-compose.yml -f docker-compose.prod.yml pull && up -d` |

Because the `api-contract` job checks every API change, a backend change that would break the web or mobile client fails **before** merge, not after. That is the main thing that makes merging easier.

## Branching and merging rules

1. Short-lived feature branches from `main`: `feature/B2.3-state-machine`, `feature/F2.4-labels`, `feature/K4.3-sync`. Use the task ID from the plans.
2. An API change goes in its own small pull request first (`api/openapi.yaml` only), reviewed by the consumers. Implementation follows in the next pull requests.
3. A pull request merges only when its CI jobs and the `e2e` job are green.
4. Every merge to `main` is deployed to the test server automatically, so everyone always tests against the latest merged version.
5. Images are tagged with the git SHA; a release is a git tag (`v1.0.0`) that also tags the images. Rolling back means deploying the previous tag.

## Environments and secrets

| Environment | Where | Compose files | Data |
| --- | --- | --- | --- |
| Local | each developer's machine | base + dev | seeded demo data (`backend` dev profile) |
| Test | university or Uzbekistan cloud VM | base + prod | anonymised copy of pilot data |
| Production | university data centre or Uzbekistan cloud (NFT-3.5) | base + prod | real data, backups to a separate host |

- `.env.example` lists every variable with a dummy value and is committed. Real `.env` files are never committed.
- In test and production, secrets come from the CI secret store or Docker secrets, not from files in the repository.
- Production limits memory and CPU per container (`deploy.resources.limits`) to match §9.1 sizing.

## Production notes

- Sizing from TZ §9.1: application server 8 vCPU / 16 GB RAM, database server 8 vCPU / 32 GB RAM / 500 GB SSD. Postgres can run as a container on the database server or as a managed service; keep its volume on SSD.
- Backups (NFT-2.2–2.4): the `backup` container runs a daily `pg_dump` and archives WAL hourly to a host outside the main servers; MinIO buckets are mirrored with `mc mirror`. Run a restore drill every quarter.
- Updates outside working hours (NFT-5.4): `docker compose pull` then `up -d`; Flyway migrates the database on backend start.
- Monitoring: add `prometheus`, `grafana` and `node-exporter` containers in the prod compose file to watch the 99.5% uptime target (NFT-2.1).

## Tasks by milestone

| Milestone | Task | Owner |
| --- | --- | --- |
| M1 | Monorepo, `docker-compose.yml` + dev overrides, Nginx, Postgres, Redis, MinIO, Prism mock, `.env.example` | Backend |
| M1 | Backend and web Dockerfiles, CI build jobs | Backend, Frontend |
| M1 | Android build image and CI job; macOS runner for iOS and XCFramework | KMP, iOS |
| M1 | `api-contract` job (Spectral + oasdiff) | Backend |
| M2 | `e2e` job with full stack + Playwright smoke test | Frontend |
| M2 | Auto-deploy to the test server on merge | Backend |
| M3 | Mailpit in dev; Telegram bot pointed at a test bot | Backend |
| M6 | Prod compose: TLS, limits, backup container, monitoring | Backend |
| M6 | Restore drill from backup into a fresh compose stack | Backend |
| M7 | Production install guide (§13) based on the compose files | Backend |

## Questions to decide

- [ ] One monorepo, or separate repositories per part?
- [ ] GitHub or GitLab (CI syntax and container registry)?
- [ ] Docker Compose in production, or Kubernetes later if TTPU's IT already runs it?
- [ ] macOS CI: GitHub-hosted macOS runners, Xcode Cloud, or an office Mac mini?
