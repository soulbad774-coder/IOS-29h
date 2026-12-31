# IOS-29h Glass Launcher — requested upgrade roadmap

## Compatibility rule
Preserve existing launcher, app launch, dock, wallpaper, Dynamic Island, accessibility volume controls, keyboard input and control-center behavior. Each stage must pass the GitHub Actions debug APK build before the next stage starts.

## Stages
1. [x] Shared real liquid glass (Build #43 SUCCESS): Android 13+ AGSL lens refraction, chromatic edge separation, brighter pearl rim/specular highlight and live accelerometer-driven redraw; Android 12 and older blurred-wallpaper fallback. Shared surfaces remain used by icons, dock, panels and keyboard keys. Build required for this stage.
2. [x] Large two-line transparent 3D glass clock and date (Build #45 SUCCESS).
3. [x] Charging screen: liquid orb, percentage, droplets, Boost action, time-to-full, wattage and temperature (Builds #47–#50 SUCCESS; unavailable hardware values are labelled).
4. [x] Lock screen visual: glass notification card, torch/camera shortcuts and decorative glass PIN keypad (Build #62 SUCCESS). Android system lock/PIN remains the actual security boundary; keypad is display-only and does not collect or store PIN.
5. [x] Clock settings: font, color, size, alignment, one/two lines, 24-hour format and battery fill (Build #54 SUCCESS).
6. [x] Glass settings: Clear–Frosted, separate Home/Lock wallpaper, sound, tap tune and Off/Light/Medium/Strong vibration (Build #62 SUCCESS; Kotlin annotation compile issue fixed in `db8d736`).
7. [x] Search button and blurred app drawer (Builds #63–#64 SUCCESS).
8. [x] Keyboard: rounded glass keys, half-height yellow tilt-reactive liquid and raised yellow droplet on press (Build #69 SUCCESS).
9. [x] Control center: Wi-Fi, mobile data and liquid brightness/volume sliders (Builds #70–#71 SUCCESS).

- Stage 3 integration commits: `d7a4adfd952a25ab5b1e2723e5d95b3081c1ee89`, `87658300a5b69b2592cf15592dee6b4ec670bc6e`, `e38afb68e7324bfc4312e49f45c0ac2e75f66986`, `09262da195e6f0e6f1ff9fbee4ab8934f3ec0b6a` (Builds #47–#50 SUCCESS).\n\n- Stage 5 clock settings commit: `4b0d089359f2661a118b1b41f9818fc70115ea39` (Build #54 SUCCESS).\n- Stage 6 glass settings commits: `55bb5c9f852d8435072ac9771f0d7d66b60ac3cb`, `2a7b3d3265de4f4a546d3e910bfcb60885217986`, `1186f4309baf6a553ce8f51fe028e99211344c43`, `7227b40a68a190bc0290c9732f3055c37bd22e8` (Build #62 SUCCESS).\n\n10. [ ] Video-reference visual overhaul: immersive oversized glass clock, floating icon layout and dock, dedicated PIN-entry screen, refined glass settings panels and two-tone liquid keyboard. Preserve all launcher behavior while matching the supplied 60-second reference video.

- Home-screen correction in progress: replace the always-visible long app list and text-heavy utility strip with an 8-icon home grid, a dedicated searchable full-screen app drawer, and a four-icon glass dock. Existing Clock/Glass settings retain access to wallpaper, sound, vibration and control-center options. Build verification pending.\n\n## Validation
- Stage 2 implementation commit: `de50b4887178df2fdb7becd457f1e25521f44066` (Build #45 SUCCESS).\n- Stage 1 implementation commit: `feb368f50d646fe3f0a74c0f819b2ac50f65d1e3`.
- Do not mark a stage build-tested until its GitHub Actions run succeeds.
- Request a real-device screenshot comparison after every successful stage; CI build success alone does not prove visual correctness.

- Stage 7 implementation: Search button filters installed apps live; app grid now sits inside a shared Glass drawer panel (Builds #63–#64 SUCCESS; commits `1cbe827ccb449f5762f19420f9dc2aa2a143b9eb`, `dd04c0785f268434ccc621e5fa2abaabaab4e6c7`).

- Stage 8 implementation: increased key glass corner radius; yellow liquid wave now sits at half-height, responds to tilt and press energy, and raises a highlighted droplet at the pressed key position (Build #69 SUCCESS).\n- Stage 9 implementation: network settings tiles plus live percentage-labelled liquid brightness and media-volume sliders with upgraded glass styling (Builds #70–#71 SUCCESS).
