# Galaxy S22 Android device test

**2 December 2026 · Raqamli Inventar · Samsung Galaxy S22 (SM-S901E) · Android 16 (API 36)**

Sign-in with an authenticator code, PIN changes, and the My Items asset card worked on the phone with a local demo backend. The run exposed a built-in PIN and confusing PIN prompts. These findings are open.

## Setup

- Installed the backend-enabled debug build as `uz.ttpu.inventar.debug`. The app already installed on the phone used a different signing key.
- Set the API base URL to `http://localhost:8080/` and routed the phone to the development machine with `adb reverse tcp:8080 tcp:8080`.
- Used demo credentials and an asset from a local fixture based on `api-docs.json`. The test exercised the app’s authenticator code submission and response handling against that fixture.

## Results

| Check | Observed result |
| --- | --- |
| Install and launch | The debug app installed alongside the existing app and reached sign-in. |
| Incorrect authenticator code | Sign-in stayed on the verification screen and displayed an error. |
| Correct authenticator code | Sign-in opened Home for the demo account. |
| Change PIN in Profile | The app showed “PIN updated”. After locking, it rejected the old PIN and accepted the new one. |
| Return from the background | After about two seconds away, the app requested the PIN and accepted the new one. |
| My Items and asset card | My Items listed the demo microscope and opened its card with the inventory number, status, and category. |

## Open findings

| Finding | Reproduction and result |
| --- | --- |
| A built-in PIN unlocks a fresh account | Sign in on a fresh install, open Profile, tap **Lock app now**, and enter the built-in PIN. The app unlocks before the user has created a PIN. |
| The signed-out PIN shortcut leads to an unusable keypad | On the sign-in screen, tap **Sign in with PIN**. The keypad asks the user to sign in with their credentials first, and reaching the credentials link requires scrolling on this phone. |
| PIN timing copy conflicts with the observed prompt | With PIN unlock enabled, send the app to the background and reopen it after about two seconds. The app requests a PIN immediately. The PIN screen says it will ask again after 30 minutes of inactivity. |
| English Home contains an Uzbek greeting | Select English and open Home. The English greeting is followed by “Salom!”. |

## Validation scope

Before the phone run, the backend-enabled debug and unsigned release builds passed. Android lint reported zero issues. The coverage gate, 145 unit tests, and 36 emulator UI tests passed. This phone report covers the manual checks above. Live university sign-in and backend behavior still need a reachable backend and a test account enrolled in authenticator verification.
