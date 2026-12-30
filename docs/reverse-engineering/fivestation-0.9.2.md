# FiveStation 0.9.2 — Static APK Analysis

**Analysis target:** user-provided `FiveStation-0.9.2.apk`  
**APK size:** 83.5 MiB  
**Archive entries:** 304  
**APK SHA-256:** `e17807f85dadeb74291bee0c9c26dd57942a02fdf2792b9dfb2a5595349d6491`  
**Analysis type:** static inspection of APK ZIP entries, DEX strings, ELF headers/dependencies, exported symbols, and native-library strings.  
**Runtime validation:** not performed.

This document records observations from the supplied APK. It is not a claim that the app's full original source has been recovered.

## 1. Application identity

DEX strings identify the package namespace as:

- Application package: `com.thegwchr.fuzzy`
- Main native activity class referenced by JNI: `com.thegwchr.fuzzy.GTAVNativeActivity`
- Mod manager class referenced by JNI: `com.thegwchr.fuzzy.PsModsManager`
- Trainer bridge JNI namespace: `com.gtavsource.android.TrainerBridge`

The APK contains a `classes.dex`, native ARM64 libraries and game-support assets. The original application code is not included in this repository.

## 2. Native library inventory

All native libraries found in `lib/arm64-v8a/`:

| Library | Size (bytes) | Observed role |
|---|---:|---|
| `libgtav.so` | 71,269,088 | Main native game engine; exports `ANativeActivity_onCreate` and JNI methods for `GTAVNativeActivity`. |
| `libgsl_alloc_hook.so` | 3,594,576 | Trainer/DLC integration strings, ImGui Vulkan UI and game-specific hooks. |
| `libarchive_jni.so` | 1,422,976 | JNI archive extraction; libarchive supports ZIP, RAR/RAR5, 7z, TAR and gzip paths. |
| `libfzvulkan.so` | 501,625 | Vulkan driver forwarding/custom driver loader; depends on trainer and allocation-hook libraries. |
| `libhook_impl.so` | 262,260 | Shared hook implementation; exposes hook helpers for Android loader functions and allocation functions. |
| `libmenyoo.so` | 295,008 | Menyoo-derived trainer component; references vehicle, XML, config and Menyoo data paths. |
| `libshv_ext.so` | 186,272 | Additional native dispatch hook and GTA native lookup layer. |
| `libopeniv.so` | 81,976 | OpenIV-Mods path redirection; hooks file APIs and patches the GOT in `libgtav.so`. |
| `libtrainerbridge.so` | 65,728 | JNI/native bridge for trainer commands, snapshots, catalogue and hook ticks. |
| `libperfhud_jni.so` | 17,352 | Performance HUD JNI and Vulkan presentation hook. |
| `libfuel.so` | 20,264 | Fuel feature tick/config integration with Menyoo. |
| `libmain_hook.so` | 4,400 | Hooks Android dynamic loader entry points. |
| `libfile_redirect_hook.so` | 4,184 | Exposes `fopen` redirection hook. |
| `liblse_v80.so` | 8,688 | Small support library; role not established from current strings. |

## 3. Reconstructed component relationships

```text
Android application (com.thegwchr.fuzzy)
|
+-- GTAVNativeActivity
|   +-- libgtav.so
|   |   +-- libfzvulkan.so
|   |   +-- libmain_hook.so
|   |   +-- libfile_redirect_hook.so
|   |
|   +-- libarchive_jni.so
|       +-- PsModsManager.nativeExtractAll(...)
|
+-- OpenIV-Mods path layer
|   +-- libopeniv.so
|   +-- libhook_impl.so
|   +-- redirects game archive paths into mods/DLC locations
|
+-- Trainer system
|   +-- libgsl_alloc_hook.so
|   +-- libtrainerbridge.so
|   +-- libmenyoo.so
|   +-- libshv_ext.so
|   +-- libfuel.so
|
+-- Performance overlay
    +-- libperfhud_jni.so
```

The dependency list and symbol/string references support these relationships. Exact initialization order and all call paths still require dynamic validation.

## 4. File and mod handling evidence

DEX strings expose the following UI and implementation clues:

- Mod import UI advertises ZIP, RPF, OIV and individual model/data files such as YFT, YTD, YDD and YMT.
- Archive extraction is exposed through `PsModsManager.nativeExtractAll`.
- The native archive library contains support for ZIP, RAR, RAR5, 7-Zip and TAR formats.
- Game data paths include `files/game/common.rpf`, `files/game/update/update.rpf` and `files/game/mods/update/update.rpf`.
- DLC locations include `mods/update/x64/dlcpacks`, `mods/update/android/dlcpacks` and corresponding non-mod paths.
- DEX strings describe import flows for vehicles, skins, replace mods, DLC and graphics, plus Menyoo XML installation.
- DEX strings mention `dlclist.xml` generation and repair of installed DLC packs.

These strings establish that the APK contains mod-management workflows. They do **not** prove that every arbitrary PC mod or every file format will work.

## 5. OpenIV-Mods native layer

Strings in `libopeniv.so` reveal:

- File API hooks for `open`, `open64`, `__open_2`, `access`, `stat`, `lstat`, `fstat`, `fopen` and `opendir`.
- GOT patching against `libgtav.so`.
- Redirection paths involving `/x64/dlcpacks/`, `/android/dlcpacks/`, and an `OpenIV-Mods` directory.
- A disable marker at `files/openiv.disabled`.
- A worker thread that waits for `libgtav.so` before installing hooks.

This is an Android-native file redirection implementation, not proof that the Windows OpenIV desktop application or its plugins run on Android.

## 6. Trainer and hook layer

Strings and exported symbols in `libtrainerbridge.so` identify functions including:

- `trainerbridge_install_hooks`
- `trainerbridge_tick_process`
- `trainerbridge_tick_ped_info`
- `trainerbridge_tick_lan`
- `trainerbridge_version`
- `trainerbridge_repair`
- `tb_native_call`
- JNI calls for enabling, visibility, garage session, submit, snapshot and catalogue.

The trainer bridge contains explicit compatibility checks for a GTA engine identified in strings as version `1.61.1`. It logs when expected instruction bytes do not match and when hooks cannot be installed.

The allocation-hook library contains references to game-specific hook locations and a Menyoo-derived Android trainer. Those offsets and fingerprints are build-specific and must not be reused without independently validating the exact target binary.

## 7. ScriptHook/ASI compatibility assessment

The inspected APK includes Android-native hook and trainer components. This is not the same thing as a Windows ScriptHookV/ASI runtime.

No evidence in this static pass establishes support for arbitrary Windows PE `.dll` or `.asi` binaries, Windows .NET assemblies, DirectShow, or the Windows ScriptHookVDotNet runtime. Such components cannot be assumed loadable in the Android ARM64 process.

## 8. Security and compatibility notes

- The APK contains proprietary game engine code and game key/decryption assets. They are intentionally not copied into this repository.
- Do not publish the APK, extracted native binaries, proprietary game data, private keys or decryption tables.
- Game-specific hooks can crash the process if the engine version or instruction layout differs.
- Mod installation should use a backup/restore strategy and validate archive paths before writing.
- Runtime testing should be performed on a legally obtained game-data installation and offline single-player.

## 9. Remaining analysis work

1. Decode the binary Android manifest and enumerate activities, services, providers, permissions and exported components.
2. Recover Java/Kotlin class and method structure from DEX using JADX or an equivalent decompiler.
3. Map JNI registrations and call sites between the app layer and native libraries.
4. Inspect ELF build IDs, symbol tables and relocations for each native library.
5. Compare the game-data path resolver with the OpenIV redirection layer.
6. Validate archive import behaviour using harmless test archives in a disposable game-data copy.
7. Test hook initialization and failure handling on the exact supported engine build.
8. Document which mod formats are parsed, transformed, copied or actually mounted.

## 10. Method and limitations

Commands/tools used for this pass included ZIP inventory, DEX string extraction, ELF `readelf` metadata/dependency inspection, exported-symbol inspection and native `strings` extraction.

This is a static reconnaissance report. It does not include decompiled source, disassembly of proprietary game code, runtime tracing, or a working rebuild of FiveStation.
