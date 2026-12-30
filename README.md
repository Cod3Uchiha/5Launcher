# 5Launcher

An independent Android companion project for exploring, managing, and launching the FiveStation GTA V Android port.

## Current status

This repository starts the 5Launcher Android project. It is **not** the original FiveStation source code and does not contain decompiled or redistributed proprietary game binaries.

The uploaded reference APK (FiveStation 0.9.2) was inspected at the archive level. Its ARM64 native library directory included:

- `libgtav.so`
- `libopeniv.so`
- `libmenyoo.so`
- `libtrainerbridge.so`
- `libshv_ext.so`
- `libfile_redirect_hook.so`
- `libfzvulkan.so`

The DEX/native symbol pass has verified several JNI boundaries, including the archive extractor, game activity and trainer bridge. See the interface map below.

## Project goals

- Build a clean Android application shell under the 5Launcher identity.
- Inspect installed FiveStation builds and document their components.
- Provide safe file selection and mod-package inventory workflows.
- Keep user data and original game files untouched.
- Add launch/integration features only where the target app exposes a supported interface.

## Build

Open this project in Android Studio and sync Gradle. The app module targets Android 12+ devices while compiling against Android SDK 35.

## Important compatibility note

An Android ARM64 app cannot automatically load arbitrary Windows GTA V `.asi` or `.dll` plugins. PC mod compatibility requires verified format support and compatible runtime interfaces; this project does not claim universal compatibility.

## License

Source files in this repository are provided under the MIT License. This license does not apply to FiveStation, GTA V, or third-party components.

## Reverse-engineering notes

Static analysis of the user-provided FiveStation 0.9.2 APK is documented here:

- [FiveStation 0.9.2 analysis](docs/reverse-engineering/fivestation-0.9.2.md)
- [Reconstructed architecture](docs/architecture.md)
- [Mod compatibility evidence](docs/mod-compatibility.md)
- [DEX and JNI interface map](docs/reverse-engineering/dex-jni-map.md)

The analysis records observed APK contents, JNI symbols, native dependencies and strings. It does not claim recovered original source code or universal PC mod compatibility.
