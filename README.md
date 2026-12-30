# 5Launcher

An independent Android companion project for inspecting, organizing, and preparing user-owned mods for the FiveStation GTA V Android port.

## Current status

The Android app now includes a first-pass APK and ZIP inspection screen:

- Select APK and archive files through Android's document picker.
- Read APK package name, version, DEX count, native library count, and ABI directories.
- Inventory ZIP entries and detect common GTA V resource extensions such as RPF, YFT, YTD, YDD, YMT, META, and OIV.
- Inspect files without extracting, installing, or modifying them.

This is an early inspection milestone, not a complete mod installer. RAR/RAR5/7z parsing, deep RPF validation, game-directory mapping, backup/rollback, and runtime compatibility checks are not implemented yet.

## Reverse-engineering basis

The project uses static analysis of a user-provided FiveStation 0.9.2 APK as a compatibility reference. The analysis identified a Java/DEX control layer, ARM64 native libraries, archive extraction JNI, OpenIV-style path redirection, and trainer interfaces.

See:

- [FiveStation 0.9.2 static analysis](docs/reverse-engineering/fivestation-0.9.2.md)
- [DEX and JNI interface map](docs/reverse-engineering/dex-jni-map.md)
- [Reconstructed architecture](docs/architecture.md)
- [Evidence-based mod compatibility](docs/mod-compatibility.md)

The supplied [GTA V Fuzzy Persian project](https://github.com/AmirPhpDeveloper/gta-v-fuzzy-persian) is a separate localization/dubbing and patch-packaging project. It is useful as a reference for Android patch packaging and safe file reconstruction, but it is not the original FiveStation launcher source and is not copied wholesale into 5Launcher.

## Project goals

- Build a clean Android application shell under the 5Launcher identity.
- Inspect APKs and mod archives without changing source files.
- Identify supported GTA resource structures before installation.
- Provide safe file selection and game-data directory handling.
- Add transactional install, backup, and rollback workflows.
- Integrate with installed FiveStation only through verified Android interfaces.

## Compatibility rules

An Android ARM64 app cannot automatically load arbitrary Windows GTA V .asi or .dll plugins. Archive extraction is not the same as parsing a GTA resource, installing it, mounting it, or confirming it works in-game.

5Launcher uses evidence labels:

- **Detected:** extension or archive entry found.
- **Extractable:** container can be read and files extracted.
- **Recognized:** GTA resource structure has been validated.
- **Installable:** target paths and required metadata can be prepared.
- **Mounted:** game runtime actually loads the installed content.
- **Runtime-tested:** feature has been exercised in-game on the specified engine build.

A file is never marked compatible solely because its extension is recognized.

## Build

Open this project in Android Studio and sync Gradle. The app module targets Android 12+ devices while compiling against Android SDK 35.

## Safety and scope

- Never bundle or redistribute FiveStation's proprietary APK, native libraries, GTA V binaries, game data, or decryption assets.
- Keep 5Launcher package identity separate from FiveStation.
- Treat native hook offsets and signatures as version-specific.
- Never overwrite game data without a backup and successful preflight validation.
- Keep the first release useful without root or Shizuku.

## License

Source files in this repository are provided under the MIT License. This license does not apply to FiveStation, GTA V, or third-party components.
