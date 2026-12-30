# 5Launcher Architecture

5Launcher is an independent Android companion project. It uses static analysis of a user-supplied FiveStation 0.9.2 APK as a compatibility reference; it does not redistribute the original app or game binaries.

## Current understanding

FiveStation is a native Android application with a Java/DEX control layer and ARM64 native game/runtime components. The most important observed subsystems are:

- Native game host: `libgtav.so`
- Archive extraction: `libarchive_jni.so` and `PsModsManager.nativeExtractAll`
- OpenIV-style Android path redirection: `libopeniv.so`
- Hook support: `libhook_impl.so`, `libmain_hook.so`, `libfile_redirect_hook.so`
- Trainer: `libgsl_alloc_hook.so`, `libtrainerbridge.so`, `libmenyoo.so`, `libshv_ext.so`
- Vulkan driver integration: `libfzvulkan.so`
- Performance HUD: `libperfhud_jni.so`

See [the complete static analysis](reverse-engineering/fivestation-0.9.2.md).

## 5Launcher modules

| Module | Responsibility | Status |
|---|---|---|
| app | Android entry point and navigation | Implemented |
| inspection | Read APK metadata and inventory ZIP entries | First pass implemented |
| archive | Parse and safely extract supported archive formats | Planned |
| game-data | Select and validate user-owned game data directory | Planned |
| mod-catalog | Read local mod metadata and compatibility notes | Planned |
| installer | Transactional install, backup and rollback | Planned |
| integration | Launch/integrate with installed FiveStation through supported Android interfaces | Research required |

The current inspection screen reads APK package/version/ABI/DEX/native-library metadata and scans ZIP entry names for common GTA V resource extensions. It does not extract or install files. RAR/RAR5/7z support and deep RPF parsing remain future work.

## Design rules

1. Never bundle or redistribute FiveStation's proprietary APK, native libraries, GTA V binaries, game data, or decryption assets.
2. Keep 5Launcher package identity separate from FiveStation.
3. Treat native hook offsets and signatures as version-specific.
4. Never overwrite game data without a backup and a successful preflight validation.
5. Make unsupported Windows-only mod formats visibly unsupported instead of claiming they work.
6. Use Android Storage Access Framework for user-selected files and directories.
7. Keep the first release useful without root or Shizuku.

## Next implementation milestone

Expand archive inspection to RAR/RAR5/7z and validate RPF/DLC structures without writing to the game directory. After detection and validation are reliable, add a separate transactional installer with backup and rollback.
