# PhonePad

**Turn your Android phone into a Bluetooth gamepad.**

PhonePad makes your phone show up as a standard Xbox 360 style Bluetooth controller. Pair it with
any device that accepts a Bluetooth gamepad, such as a TV, PC, tablet or another phone, and play
anything that supports controllers. Only the phone needs the app. The other device just sees a
normal Bluetooth gamepad, so there is nothing to install on its side.

Built from scratch in Kotlin and Jetpack Compose. No root, no companion app, no server.

[**Download the latest APK**](https://github.com/Sutikshan-Mishra/PhonePad/releases/latest)

<p align="center">
  <img src="docs/connect.jpg" alt="PhonePad connect screen" width="48%">
  <img src="docs/controller.jpg" alt="PhonePad controller screen" width="48%">
</p>

## Features

- AMOLED black, iOS-style interface with the Inter typeface (a close match to SF Pro)
- Full Xbox 360 style layout: A/B/X/Y, D-pad, LB/RB, LT/RT, Start, Back and Guide
- Two on-screen analog sticks (left and right)
- Registers as a real Bluetooth HID gamepad, so it works with anything that accepts one
- Landscape controller screen with multi-touch, so you can hold several buttons at once
- Simple connect screen: grant permission, make the phone visible, pick the device from your paired devices

## Quick start

1. **Install** the APK from the [Releases page](https://github.com/Sutikshan-Mishra/PhonePad/releases/latest).
2. **On the other device:** open its Bluetooth settings and add a new device (on Android TV:
   Settings → Remotes & Accessories → Add accessory).
3. **On the phone:** open PhonePad, allow the Bluetooth permission, tap **Make phone visible**.
4. **Pair:** pick the phone on the other device and accept the pairing request.
5. **Connect:** back in PhonePad, tap that device in the "Paired devices" list, then **Connect**.
6. The controller screen opens and you're ready to play.

## Example: PPSSPP

PhonePad works with any game or emulator that supports a gamepad. As an example, to play PSP games in
PPSSPP, go to Settings → Controls → Control mapping and press each PSP button to bind it.
It may also auto-detect the phone as an Xbox style pad.

Suggested binding:

| PhonePad | PSP |
| --- | --- |
| D-pad | D-pad |
| Left stick | Analog stick |
| A | Cross |
| B | Circle |
| X | Square |
| Y | Triangle |
| LB / RB | L / R |
| Start | Start |
| Back | Select |

## Requirements and limitations

- Android 9 (API 28) or newer.
- The phone's Bluetooth stack must support the **HID Device** profile. Most Pixel, Motorola,
  OnePlus and Xiaomi phones do. Some Samsung and a few other OEM builds block it. If the app
  says it can't act as a gamepad, that is why.
- Only one app can own the HID Device role at a time.
- LT and RT are on/off buttons for now, not pressure sensitive.
- Sticks have no click (L3/R3) yet.

## Build from source

1. Open this folder in Android Studio (Ladybug or newer) and let it sync.
2. Plug in your phone with USB debugging on and press Run.

From the command line, run `gradle wrapper` once to generate the wrapper jar, then
`./gradlew assembleDebug`. The APK ends up in `app/build/outputs/apk/debug/`.

## Project layout

| File | What it does |
| --- | --- |
| `HidGamepad.kt` | Bluetooth HID Device setup, report descriptor and input reports |
| `Ui.kt` | Connect screen and the on-screen controller (buttons, D-pad, sticks) |
| `MainActivity.kt` | Permissions, discoverability and screen switching |

## License

Source code: [GPL-3.0-or-later](LICENSE). See [`NOTICE`](NOTICE).

## Credits

The interface uses the [Inter](https://github.com/rsms/inter) typeface under the SIL Open Font License
(see `fonts/Inter-OFL-LICENSE.txt`).

## CI and releases

`.github/workflows/build.yml` builds a debug APK on every push and pull request. Download it
from the run's **Artifacts** section in the Actions tab. Pushing a tag like `v1.0` also publishes
a GitHub Release with the APK attached. You can start a build by hand from the Actions tab too.
