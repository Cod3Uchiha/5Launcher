# Mod Compatibility — Evidence-Based Status

This document separates formats mentioned by FiveStation's own UI/DEX strings from formats whose runtime behaviour has been verified.

## Formats mentioned by the app

The inspected APK contains UI strings advertising import of:

- ZIP, RPF and OIV packages
- YFT, YTD, YDD and YMT files
- META files
- DLC packs
- Menyoo XML and vehicle data
- Graphics-related packages

The native archive library exposes ZIP, RAR, RAR5, 7z and TAR archive readers.

## What this means

An archive reader can enumerate and extract files, but it does not itself understand every GTA V resource type. Importing a package is also different from mounting its contents in the game engine.

The OpenIV-Mods native layer appears to redirect file operations from game archive paths to mod/DLC paths. The trainer/DLC hook code contains additional game-specific logic.

## Not established

The static APK inspection does not establish universal support for:

- Arbitrary PC ASI plugins
- Windows PE DLLs
- ScriptHookV plugins
- ScriptHookVDotNet assemblies
- RagePluginHook plugins
- Windows .NET/DirectShow/NAudio dependencies
- ReShade or ENB binaries

Those formats require runtime and ABI compatibility beyond archive extraction and path redirection.

## Compatibility labels for 5Launcher

Use these labels in future UI and reports:

- **Detected:** extension or archive entry found.
- **Extractable:** container can be read and files extracted.
- **Recognized:** GTA resource structure has been validated.
- **Installable:** target paths and required metadata can be prepared.
- **Mounted:** game runtime actually loads the installed content.
- **Runtime-tested:** feature has been exercised in-game on the specified engine build.

Never mark a mod as supported merely because its extension is recognized.
