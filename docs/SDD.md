# Raydial: software design document

Version 1.0.0-beta.1. This describes how the launcher works and why. If a pull request changes something written here, please update this file in the same pull request.

## 1. Purpose

Replace the stock Android TV home screen with one that shows the time and the user's apps, and nothing else.

**Goals**
1. One screen, readable from a sofa, controlled with five buttons.
2. Smooth on cheap boxes (2 GB of memory, small GPU).
3. Always usable: if something fails, the user still sees apps and can open them.
4. Nothing to distrust: no permissions, no network, small readable code base.

**Not goals**
- Recommendations, "continue watching", ads, widgets that need the internet.
- Removing system apps or tuning the device.
- Phones and tablets.

## 2. Overview

```mermaid
flowchart LR
  Remote[Remote keys] --> Main
  PM[PackageManager] --> Main
  Main[Main: Activity] --> Ui[Ui: logic and layout]
  Ui --> Painter[Painter: drawing interface]
  Main -- implements --> Painter
  Ui --> Rays[Rays: background state]
  Rays --> RaysView[RaysView: OpenGL ES 3]
  Ui --> Glow[Glow: fallback background]
```

Two layers are on the screen: `RaysView` (a `GLSurfaceView`, below) and `Main.Screen` (a normal `View` with a canvas, above).

| File | Role | Uses Android |
|---|---|---|
| `Main` | Activity, keys, app list, icons, sounds, storage, clock | yes |
| `Ui` | State, animation, layout, menus. The core of the app | no |
| `Painter` | Five drawing calls that `Ui` needs | no |
| `Item` | One icon on the wheel: an app, "More" or "Settings" | no |
| `Defaults` | Chooses apps for the wheel on the first start | no |
| `Rays` | State of the ray background: colour, tilt, ripples | no |
| `RaysView` | Draws `Rays` on its own GL thread, controls quality | yes |
| `Glow` | Fallback gradient, and the colour palette of an icon | no |
| `Squircle` | Cuts icons to a smooth rounded square | no |

**Main rule:** everything that can live without Android does. That is why the logic is tested on a computer in a second, without an emulator.

## 3. Screen and behaviour

All coordinates are for a 1920×1080 canvas, which is scaled to the real screen.

- **Wheel.** Icons sit on a circle of radius 1200, 22.5° apart, up to 3 on each side of the active one. It is endless. Movement is a critically damped spring, so it does not overshoot.
- **Active icon** is 300 px, the others are 66 % of that and dimmed to 42 %.
- **"More"** holds every app that is not on the wheel. **"Settings"** opens the system settings.
- **Menu** (hold OK): move, move to "More", app info and uninstall. On "Settings": sounds.
- **First start.** `Defaults` puts up to 5 apps on the wheel: TV apps the user installed, then preinstalled TV apps, then phone apps. System phone apps go to "More". The choice is saved at once, so newly installed apps never reshuffle the wheel.
- **Other home screens** are hidden from the lists.

## 4. Rendering and speed

- **Background** is one full-screen pass for the rays and one instanced draw for the dust, at 1280×720, scaled up by the display hardware.
- **Frame rate.** Idle: 30 fps for the background, the UI layer is not redrawn. In motion: every frame. In the background, behind an open app: nothing.
- **Quality control.** Every 8th frame is timed with `glFinish`. If the average is over 9 ms, detail drops one level:

| Level | Resolution | Dust particles |
|---|---|---|
| 0 | 1280×720 | 7000 |
| 1 | 960×540 | 4500 |
| 2 | 854×480 | 2200 |

- **Colour.** `Glow.palette` takes three colours from the pixels of the icon. `Rays.cap` limits their brightness, so yellow does not blind compared to blue.
- **Icons** are loaded on a separate thread, visible ones first. The wheel works before they arrive.

## 5. When something fails

| What | What happens |
|---|---|
| No OpenGL ES 3 | `Glow` draws a simple gradient |
| Shader does not compile | Same, and the reason goes to the log |
| GL crashes twice during start | GL stays off until the next app update |
| An app does not open | A short message, the wheel stays |
| An icon cannot be read | A grey tile with the app's name |
| Raydial itself is removed | `undo` in the installer switches the stock screen on |

## 6. Data and privacy

`SharedPreferences("home")` on the device: the order of apps on the wheel, sounds on or off, and a counter of failed background starts. Nothing else is stored and nothing leaves the device. The manifest has no `uses-permission`. The `queries` element lets the app see which apps can be launched and which home screens exist.

## 7. Compatibility

- `minSdk 26` (Android 8.0), `targetSdk 34`. Compiled against API 23; newer calls go through reflection.
- Pure Java, no libraries, no native code, so one APK fits every processor.
- Date and time follow the system language and the 12/24-hour setting.

## 8. Installer

`tools/raydial.sh` and `tools/raydial.ps1` do the same thing and must stay in step.

- `home` first asks Android nicely (`set-home-activity`). Only if the stock screen still holds the Home button does it offer to disable it.
- Only packages from a short known list are ever disabled. An unknown home screen is reported and left alone.
- After every step the script presses Home and checks what really opened. If it is not Raydial, everything is switched back on.

## 9. Testing

1. **Logic:** `test/UiTest.java`, run by `build.sh` and on every pull request: navigation, editing the wheel, menus, first start, text contrast, animations that must come to rest.
2. **On a device:** `raydial.sh report` collects model, Android version, log and frame statistics.
3. **Results** go to the table in the README.

What is not covered automatically: shaders on real GPUs, and `Main`.

## 10. Build and release

`build.sh` uses packages from the Ubuntu archive, without Gradle and the Android SDK. Without a key it signs with a throwaway debug key. The release key is kept by the owner and is never in the repository.

`tools/release.sh` builds the signed APK, the archive with installers and the checksums. They are attached to a GitHub release and are never committed.

Versions follow [semver](https://semver.org). `versionCode` grows by 1 with every release.

## 11. Known limits and plans

| Now | Plan |
|---|---|
| Checked on one device | Collect reports, fix what they show |
| Apps for the wheel are chosen automatically | A screen to choose them on the first start |
| Background cannot be turned off by hand | A "simple background" switch |
| Installing needs a computer | Look for a safe way without one |
| Shaders are adapted from React Bits | Possibly an original background, to have one license for everything |
| Own build script | A Gradle project is a welcome contribution |
