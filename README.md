# StillList

A calm, distraction-free Android app that renders your **to-do list directly onto soothing abstract wallpapers** — designed specifically for **near-zero battery drain** on older phones (3000 mAh and smaller) and older Android versions (Android 7.0+).

## Why Almost 0% Battery?

Unlike live wallpapers or timer-based widgets:
- **No `WallpaperService` / live rendering loop.** Once applied, Android draws a plain static bitmap natively — **0% ongoing CPU usage** from StillList.
- **No background polling or `WorkManager` loops.** The home screen widget sets `updatePeriodMillis="0"`.
- **Event-driven updates only.** The wallpaper re-renders once on an off-main thread only when you add, toggle, edit, delete, reorder a task, or change a style setting.
- **Lightweight stack.** Pure Kotlin + XML Views + `SharedPreferences` JSON (no Room/Compose/analytics/network bloat) and 6 full-HD WebP templates totaling **~300 KB**.

## Features

- **6 Soothing Abstract Templates** (all custom-generated, matte, calm, non-punchy):
  - *Sage Mist* (Light · Watercolor)
  - *Linen Stone* (Light · Paper)
  - *Slate Dusk* (Dark · Atmospheric)
  - *Charcoal Zen* (Dark · OLED battery-friendly)
  - *Dusk Sand* (Light · Warm Clay)
  - *Pine Silence* (Dark · Topographic)
  - Plus **Use own photo** with persistent read access and light/dark ink toggle.
- **Real-Time Static Wallpaper Sync:** Any task update inside the app or via the widget immediately updates the wallpaper (or switch to manual mode).
- **Home Screen Widget:**
  - Adaptive light/dark frosted card matching your chosen template.
  - Tap any task to mark it done/undone directly from the home screen (updates wallpaper immediately).
  - Tap `+` to open a compact floating quick-add dialog right over the home screen without launching the full app.
- **Smart Placement & Readability:**
  - Apply to **Home**, **Lock**, or **Both** screens.
  - Choose **Upper / Center / Lower** vertical anchor to stay clear of lock-screen clocks and app docks.
  - Choose **Off / Subtle / Card** text backdrop, **Small / Medium / Large** typography, date line, completion bar, and completed-task visibility.
  - Drag tasks to reorder; swipe left/right to delete; tap to edit title & priority.

## Download / Build APK with GitHub Actions

1. Push this repository to GitHub (the workflow lives at `.github/workflows/build-apk.yml`).
2. Open the **Actions** tab → select the latest **Build Android APK** run.
3. Download **`StillList-debug-apk`** from **Artifacts**, unzip it, and install `StillList-debug.apk` on the Android phone.
4. Pushing a tag like `v1.0.0` automatically attaches `StillList-debug.apk` to a GitHub Release.

## Build Locally

```bash
./gradlew testDebugUnitTest assembleDebug
```

Output APK: `app/build/outputs/apk/debug/app-debug.apk`

## Permissions

- `android.permission.SET_WALLPAPER` only (install-time permission, zero runtime permission popups, zero internet access).
