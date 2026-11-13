# Milestone 7 (Pilot & Handover): status and plan

Last updated: 05.11.2026 · Plan tasks K7.1–K7.3

## 1. Where we are

| Task | Status | PR |
|---|---|---|
| K7.1 Pilot inventory (target ≥ 98 % match) | Plan below; **not run** — needs the real commission, building and backend | — |
| K7.2 Fixes and release | Pipeline ready (signed AAB on `v*` tags), checklist in `docs/release.md`; **not released** | #30 |
| K7.3 Training (§12.3) | Plan below; materials in `docs/guides/`; **not run** | — |

## 2. K7.1 Pilot inventory

**Before:** K6.2 field test passed; staging backend with the pilot building imported from 1C; every room plate and item labelled; members' phones logged in and the session package downloaded.

**Run:** the real commission counts the pilot building with the app (offline where needed). The chair resolves conflicts on the phone. In parallel, a paper control count of a random 10 % of rooms.

**Match rate** = items whose app result (found in the expected room, or correctly marked other-room / missing) equals the paper control ÷ items in the control rooms. **Pass: ≥ 98 %.**

**Record** (as in `docs/device-test-2026-11-05.md`): rooms, items, match rate, time per room, unsent-queue size at the end, every bug with cause and fix. Bugs go into K7.2 fixes before the Play release.

## 3. K7.3 Training (TZ §12.3)

| Group | Format | Material | Exercise |
|---|---|---|---|
| Commission | Hands-on + practice count | Guide §4, field-test rooms | Download session, count 2 rooms offline, reconnect, chair resolves a planted conflict |
| MJSh, department heads | Video walkthrough + one-page sheet | `mjsh-eslatma.md`, guide §3 | Accept an item with the code, report a fault, find "Mening mulkim" |
| Warehouse | Hands-on | Guide §5 | Label verification, initial labelling of one room, issue an item |
| Security | 15-minute briefing at the gate | Guide §6 | Green / red / offline cases |

Success: every trainee finishes their exercise without help; questions go into the guide's "Muammolar" table.
