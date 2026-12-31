# Glass Launcher (Kotlin, no libraries)

## Completed and build-tested
- Home launcher, app grid, dock, wallpaper picker, clock styling and default-launcher action.
- Overlay control center and charging notifications.
- Yellow tilt-reactive liquid keyboard; piano audio is disabled.
- Android 13+ AGSL liquid-glass renderer shared by launcher tiles, dock, control center and keyboard keys: lens refraction, chromatic edge separation and tilt-driven specular highlights.
- Android 12 and older retain the blurred-wallpaper/translucent glass fallback.
- Event-only Dynamic Island: hidden by default; animated charging, unplugging and active music events (build-tested).
- Existing launcher and keyboard interactions retained.

## Remaining requested stages
1. [x] Shared AGSL liquid-glass surface and tilt-reactive highlights (Android 13+; fallback on Android 12 and older).
2. [x] Event-only Dynamic Island visibility and animation (build-tested).
3. [x] Remove tap ring/ripple animation completely (GitHub Actions build-tested).
4. [x] Redesign control center with top-right swipe, glass tiles and vertical sliders (GitHub Actions build-tested).
5. [ ] Physical volume-button overlay and accessibility setup (implementation pushed; build pending).
6. [ ] Spring animations for app launch/close and drawer.
7. [ ] Eight home-screen styles with long-press switching.
8. [ ] Final keyboard polish and validation.

Each stage must pass GitHub Actions before the next stage begins.
