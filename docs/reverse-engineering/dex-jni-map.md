# FiveStation 0.9.2 — DEX and JNI Interface Map

**Input:** user-provided FiveStation-0.9.2.apk  
**DEX files inspected:** classes.dex (2,330,480 bytes), classes2.dex (49,116 bytes)  
**Native ABI inspected:** arm64-v8a  
**Method:** direct DEX table parsing (class definitions, class data, method IDs and access flags), plus ELF dynamic-symbol inspection with readelf.  
**Limitations:** this is structural analysis, not a full Java decompilation. Method bodies, initialization order and runtime behavior have not been reconstructed or tested.

## 1. Main Java-side components

| Class | Observed responsibility |
|---|---|
| com.thegwchr.fuzzy.GTAVNativeActivity | Main game activity and JNI boundary for native game/input functions. |
| com.thegwchr.fuzzy.PsModsManager | Mod picker, archive preparation, mod registry, install/toggle/delete flows, DLC reconciliation and trainer/Menyoo synchronization. |
| com.thegwchr.fuzzy.GameFolders | Resolves and creates game/user folders. |
| com.thegwchr.fuzzy.GameImport | Imports game data from folders or ZIP archives; validates and installs depot files. |
| com.openiv.gtavloader.BhaiMenuService | Floating trainer/menu service; scans add-ons, custom vehicles and skins, and exposes trainer UI. |

The DEX contains two files: classes.dex (1,349 class definitions) and classes2.dex (17 class definitions). The package contains both game-facing classes and a separate OpenIV/trainer-facing namespace.

## 2. JNI boundary: archive extraction

Java declaration recovered from DEX:

- Class: com.thegwchr.fuzzy.PsModsManager
- Method: nativeExtractAll(String inputPath, String outputDirectory)
- Return type: String
- Access flags: native + static (DEX access flags 0x0109)

Matching ELF export in libarchive_jni.so:

- Java_com_thegwchr_fuzzy_PsModsManager_nativeExtractAll
- ARM64 symbol address: 0x10f5ac
- Symbol size: 1,340 bytes

This establishes a direct Java-to-native extraction call. Java-side helper methods include ensureNativeArchive, extractArchiveToTempDir, needsArchiveConvert, readZipBytes, readZipHead and installModFromFile. The exact archive dispatch and extraction rules still require method-body analysis.

## 3. JNI boundary: game activity

Class: com.thegwchr.fuzzy.GTAVNativeActivity

DEX declares the following native methods:

| Method | Signature | Likely interface area from method name |
|---|---|---|
| nativeBackKey | (Z)V | Back-key state |
| nativeBatteryStats | (FFZ)V | Battery/performance telemetry |
| nativeCrashRelay | (II)V | Crash relay |
| nativeInOnlineSession | ()Z | Session state |
| nativeInviteGamer | (J)V | Invite action |
| nativeJoinGamer | (J)V | Join action |
| nativeOverlayClosed | ()V | Overlay lifecycle |
| nativeSetDisplayRefreshRate | (F)V | Display refresh rate |
| nativeSetRefreshRates | ([F)V | Available refresh rates |
| nativeSetTextInputVisible | (Z)V | Text input visibility |
| nativeSubmitTextInputResult | (ILjava/lang/String;Z)V | Text input result |
| nativeTouchDrawList | ([F)I | Touch UI draw list |
| nativeTouchEditor | (IIIFFF)Z | Touch editor interaction |
| nativeTouchGlyph | (III[I)V | Touch glyph data |
| nativeTouchGyro | (FFZ)V | Gyroscope input |
| nativeTouchHint | (I)Ljava/lang/String; | Touch hint lookup |
| nativeTouchPreview | (I[F)I | Touch preview |
| nativeWantsPointerCapture | ()Z | Pointer capture request |

Matching exported symbols were found in libgtav.so for all of the above game-activity methods. This confirms the JNI method names and native implementation boundary; it does not establish the internal behavior of the proprietary game engine.

## 4. JNI boundary: trainer bridge

The native library libtrainerbridge.so exports these Java JNI methods under com.gtavsource.android.TrainerBridge:

- nativeSetEnabled
- nativeSetVisible
- nativeSetGarageSession
- nativeSubmit
- nativeSnapshot
- nativeCatalog

It also exports native-side functions:

- trainerbridge_install_hooks
- trainerbridge_tick_process
- trainerbridge_tick_ped_info
- trainerbridge_tick_lan
- trainerbridge_repair
- trainerbridge_version
- trainerbridge_mirror_available
- trainerbridge_disable_autohook

libgsl_alloc_hook.so has unresolved dynamic references to trainerbridge_tick_process, trainerbridge_tick_ped_info and trainerbridge_disable_autohook. This is direct ELF dependency evidence that the allocation/trainer hook layer calls into the trainer bridge.

## 5. Additional JNI observations

- libperfhud_jni.so exports JNI methods for PsBenchmarkHud: nativeResetAvg, nativeSample, nativeSyncPerfHudMutex, nativeSetInGamePerfHud and nativeGetInGamePerfHud.
- libshv_ext.so exports JNI_OnLoad. Its Java registration path may therefore use RegisterNatives rather than exported Java_* symbols. The exact registered table has not yet been recovered.
- The APK contains strings for libfzvulkan.so, libgsl_alloc_hook.so, libgtav.so and libshv_ext.so, plus a loadLibrary reference. This is evidence that these libraries are loaded by the app, but does not establish the exact order.

## 6. Mod-installation flow (structural reconstruction)

The DEX method inventory supports this high-level flow:

1. The user selects a mod URI through openModFilePicker / onModUriPicked.
2. installModFromFile coordinates the import.
3. Archive preparation may use ensureNativeArchive, extractArchiveToTempDir and nativeExtractAll.
4. Helpers inspect archive entries, file signatures and DLC/RPF candidates.
5. Registry and game folder helpers track installed content.
6. DLC reconciliation and repair helpers inspect installed packs.
7. syncToTrainerAndMenyoo bridges installed mod state into trainer/Menyoo-related components.

This is a call-surface reconstruction from class/method names. It is not a proven execution trace; call order and conditional branches need bytecode-level analysis.

## 7. Architecture implications for 5Launcher

The most useful independent design boundary is to keep these concerns separate:

- Android document picker and permission handling.
- Safe archive inspection and extraction.
- Mod-type detection and validation.
- Game-directory mapping and backup/rollback.
- DLC metadata and load-list validation.
- Optional trainer integration behind a versioned adapter.

5Launcher should not copy FiveStation's proprietary libraries or reuse its private hook offsets. Implement the file-management layer independently, and only add native game integration where the target game build and interfaces are legally available and independently validated.


## 9. Android manifest and process layout

The binary AndroidManifest.xml was decoded from the APK's resource-XML chunks.

| Manifest field | Decoded value |
|---|---|
| Package | com.thegwchr.fuzzy |
| Version name | 1.61.1 |
| Version code | 6 |
| minSdkVersion | 30 (Android 11) |
| targetSdkVersion | 36 |
| Launcher activity | com.thegwchr.fuzzy.LauncherActivity (exported) |
| Update activity | com.thegwchr.fuzzy.UpdateActivity (not exported) |
| Game activity | com.thegwchr.fuzzy.GTAVNativeActivity (not exported, process :game) |
| Download service | com.thegwchr.fuzzy.DownloadService (not exported, foreground service type 1) |
| Install result receiver | com.thegwchr.fuzzy.InstallResult (not exported) |

The game activity declares the native library metadata value `gtav`. This aligns with the `libgtav.so` binary and the JNI exports mapped above. The separate `:game` process is an important architectural boundary: trainer and mod-manager services in the main process may need IPC or file-based coordination with the game process.

Declared permissions include INTERNET, ACCESS_NETWORK_STATE, FOREGROUND_SERVICE, FOREGROUND_SERVICE_DATA_SYNC, POST_NOTIFICATIONS, WAKE_LOCK, REQUEST_INSTALL_PACKAGES, MANAGE_EXTERNAL_STORAGE and VIBRATE. The manifest also declares optional gamepad and Vulkan level 1 features.

These are declarations only; actual runtime grants, service start conditions and inter-process communication behavior were not tested.


## 10. libshv_ext initialization path (AArch64 disassembly)

The exported JNI_OnLoad in libshv_ext.so was disassembled with llvm-objdump. It calls an internal start_once routine and returns JNI version 0x00010006 (JNI 1.6).

The inspected start_once routine:
1. Opens /proc/self/cmdline and reads the current process command line.
2. Checks whether the process command line contains the FiveStation package identifier.
3. If the process does not match, it logs and returns without starting the extension workers.
4. If the process matches, it reads /proc/self/maps, walks loaded ELF program headers using dl_iterate_phdr, and creates detached worker threads.

The library also contains strings for libopeniv.so and a private trampoline file named .shvext_tramp. This is evidence of process-aware initialization and runtime module inspection. The exact work performed by the worker threads is not yet established.

This disassembly strengthens the earlier process-layout finding: libshv_ext is designed to avoid starting its extension logic in unrelated app processes, consistent with the game activity running in a separate :game process. No runtime behavior was tested.

## 11. Reproducibility and next work

Reproduce the structural scan with:
- unzip -l FiveStation-0.9.2.apk
- readelf -Ws lib/arm64-v8a/libgtav.so
- readelf -Ws lib/arm64-v8a/libarchive_jni.so
- readelf -Ws lib/arm64-v8a/libtrainerbridge.so
- readelf -Ws lib/arm64-v8a/libperfhud_jni.so
- readelf -Ws lib/arm64-v8a/libshv_ext.so

Next analysis steps:
1. Decode AndroidManifest.xml and map components/permissions.
2. Disassemble selected DEX methods around installModFromFile, nativeExtractAll, ensureNativeArchive and syncToTrainerAndMenyoo.
3. Inspect JNI_OnLoad in libshv_ext.so and identify any registered native method table.
4. Inspect ELF dependencies and build IDs for the remaining native libraries.
5. Validate import behavior with harmless archives in a disposable test environment.

No FiveStation APK, proprietary game binary, native library or decompiled source is included in 5Launcher.
