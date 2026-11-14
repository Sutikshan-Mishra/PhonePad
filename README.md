# PhonePad

Turns your Android phone into a Bluetooth gamepad (Xbox 360 style layout) so you can play
PSP games in PPSSPP on an Android TV. Only the **phone** needs this app. The TV just sees a
normal Bluetooth controller, so there is nothing to install on the TV side.

## Build

1. Open this folder in Android Studio (Ladybug or newer). Let it sync.
2. Plug in your phone (USB debugging on) and press Run.

Command line: run `gradle wrapper` once to generate the wrapper jar, then `./gradlew assembleDebug`.
APK ends up in `app/build/outputs/apk/debug/`.

## Use

1. On the TV: Settings → Remotes & Accessories → Add accessory (Bluetooth pairing mode).
2. On the phone: open PhonePad, allow the Bluetooth permission, tap **Make phone visible**.
3. Pick the phone on the TV and accept pairing.
4. Back in PhonePad, tap the TV in the "Paired devices" list → Connect.
5. The controller screen opens. In PPSSPP: Settings → Controls → Control mapping, and
   press each PSP button to bind it (or it may auto-detect as an Xbox-style pad).

Suggested PPSSPP binding: D-pad → D-pad, left stick → analog, A → Cross, B → Circle,
X → Square, Y → Triangle, LB → L, RB → R, Start → Start, Back → Select.

## Notes

- Needs Android 9+ on the phone and a phone whose Bluetooth stack supports the HID Device
  profile. Most Pixels, Motorola, OnePlus and Xiaomi phones work. Some Samsung and a few
  other OEM builds block it. If the app says "can't act as a gamepad", that's why.
- Only one app can own the HID Device role at a time.
- Works with anything that accepts a Bluetooth gamepad (PCs, tablets, other phones too).
- Sticks have no click (L3/R3) yet.

## CI

`.github/workflows/build.yml` builds a debug APK on every push and pull request. Download it
from the run's **Artifacts** section on GitHub (Actions tab). Push a tag like `v1.0` and it also
publishes a Release with the APK attached. You can trigger a build by hand from the Actions tab too.
