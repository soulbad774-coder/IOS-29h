# IOS-29h Glass Launcher — requested upgrade roadmap

## Compatibility rule
Preserve existing launcher, app launch, dock, wallpaper, Dynamic Island, accessibility volume controls, keyboard input and control-center behavior. Each stage must pass the GitHub Actions debug APK build before the next stage starts.

## Stages
1. [x] Shared real liquid glass (Build #43 SUCCESS): Android 13+ AGSL lens refraction, chromatic edge separation, brighter pearl rim/specular highlight and live accelerometer-driven redraw; Android 12 and older blurred-wallpaper fallback. Shared surfaces remain used by icons, dock, panels and keyboard keys. Build required for this stage.
2. [x] Large two-line transparent 3D glass clock and date (Build #45 SUCCESS).
3. [x] Charging screen: liquid orb, percentage, droplets, Boost action, time-to-full, wattage and temperature (Builds #47–#50 SUCCESS; unavailable hardware values are labelled).
4. [ ] Lock screen visual: glass notification card, torch/camera shortcuts and decorative glass PIN keypad (implementation committed; build pending). Android system lock/PIN remains the actual security boundary; keypad is display-only and does not collect or store PIN.
5. [ ] Clock settings: font, color, size, alignment, one/two lines, 24-hour format and battery fill.
6. [ ] Glass settings: Clear–Frosted, separate Home/Lock wallpaper, sound, tap tune and Light/Medium/Strong vibration.
7. [ ] Search button and blurred app drawer.
8. [ ] Keyboard: rounded glass keys, half-height yellow tilt-reactive liquid and raised yellow droplet on press.
9. [ ] Control center: Wi-Fi, mobile data and liquid brightness/volume sliders.

- Stage 3 integration commits: `d7a4adfd952a25ab5b1e2723e5d95b3081c1ee89`, `87658300a5b69b2592cf15592dee6b4ec670bc6e`, `e38afb68e7324bfc4312e49f45c0ac2e75f66986`, `09262da195e6f0e6f1ff9fbee4ab8934f3ec0b6a` (Builds #47–#50 SUCCESS).\n- Stage 4 lock-screen implementation commits: `cfe3e57dc78580b08f7b605d18e5209e266d7a1e`, `39fc1e67610f6b3a42a6d9af0ee4feefbae77596` (build pending).\n\n## Validation
- Stage 2 implementation commit: `de50b4887178df2fdb7becd457f1e25521f44066` (Build #45 SUCCESS).\n- Stage 1 implementation commit: `feb368f50d646fe3f0a74c0f819b2ac50f65d1e3`.
- Do not mark a stage build-tested until its GitHub Actions run succeeds.
- Request a real-device screenshot comparison after every successful stage; CI build success alone does not prove visual correctness.
