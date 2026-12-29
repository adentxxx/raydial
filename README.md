# Raydial

**English** · [Русский](README.ru.md)

[![Build](https://github.com/adentxxx/raydial/actions/workflows/build.yml/badge.svg)](https://github.com/adentxxx/raydial/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3ddc84)

A calm home screen for Android TV. A big clock, a wheel of large app icons and a beam of light that takes its colour from the app you select. Nothing else: no banners, no recommendations, no ads.

[![Raydial in motion](docs/media/intro.webp)](docs/media/intro.mp4)

<sub>Click the picture for the full video with sound. App icons belong to their owners and come from the apps installed on the test device.</sub>

> **Status: beta.** So far it has been used on one TV box. [Your device report](https://github.com/adentxxx/raydial/issues/new?template=device-report.yml) helps the most.

## What it does

- **Endless wheel** of your apps with their own icons. Long-press OK to move an app, hide it in "More" or uninstall it.
- **Living background** drawn by the GPU. It reacts to every turn and click, and lowers its own detail if the device is slow.
- **Quiet sounds** for moving, opening and going back. They can be turned off.
- **No permissions at all.** No internet access, no accounts, no tracking. The app is about 280 KB.
- **English and Russian**, chosen by the system language.

## Install

You need a computer with [adb](https://developer.android.com/tools/releases/platform-tools), on the same network as the TV.

1. On the TV: **Settings → System → About**, press **Android TV OS build** 7 times. Then in **Developer options** turn on **USB debugging** (some devices also have **Network debugging**).
2. Find the IP address of the TV: **Settings → Network**.
3. Download the `.zip` from [Releases](https://github.com/adentxxx/raydial/releases), unpack it and open a terminal in that folder.

| | macOS, Linux | Windows |
|---|---|---|
| Install or update | `bash raydial.sh install 192.168.1.50` | `powershell -ExecutionPolicy Bypass -File raydial.ps1 install 192.168.1.50` |
| Make it the home screen | `bash raydial.sh home 192.168.1.50` | `powershell -ExecutionPolicy Bypass -File raydial.ps1 home 192.168.1.50` |
| **Go back to the stock screen** | `bash raydial.sh undo 192.168.1.50` | `powershell -ExecutionPolicy Bypass -File raydial.ps1 undo 192.168.1.50` |

`install` changes nothing else: you can open Raydial like any other app and look around. `home` asks before switching the stock home screen off. It is only disabled, never deleted. Keep debugging on, because `undo` needs it.

## Tested devices

| Device | Chip, memory | Android | Raydial | Result |
|---|---|---|---|---|
| Xiaomi TV Box S 3rd Gen (MiTV-AFMU0) | Amlogic S905X5M, 2 GB | 14, Google TV | 1.0.0-beta.1 | ✅ Works |

✅ works · ⚠️ works with problems · ❌ does not work

**Add yours:** run `raydial.sh report <ip>` (or `raydial.ps1 report <ip>`), then fill in the [device report](https://github.com/adentxxx/raydial/issues/new?template=device-report.yml). The report has no IP address, serial number, accounts or list of apps.

Raydial needs Android 8.0 or newer. Without OpenGL ES 3 it shows a simpler background. Some manufacturers may not let you replace the home screen.

## Remote

| Button | Action |
|---|---|
| ← → | Turn the wheel |
| OK | Open the app |
| Hold OK, or Menu | Move, hide, app info and uninstall. On "Settings": sounds |
| Back | Leave "More" or close the menu |

## Take part

- 💡 **Ideas and talk:** [Discussions](https://github.com/adentxxx/raydial/discussions)
- 🐞 **Something broke:** [open an issue](https://github.com/adentxxx/raydial/issues/new/choose)
- 🔧 **Your own version or fix:** fork, make a branch, open a pull request. See [CONTRIBUTING.md](CONTRIBUTING.md).

How it is built inside: [design document](docs/SDD.md). What changed: [changelog](CHANGELOG.md). Please keep to the [code of conduct](.github/CODE_OF_CONDUCT.md).

## License

The code is [MIT](LICENSE). The background shaders are adapted from React Bits and the fonts have their own licenses, see [NOTICE.md](NOTICE.md).
