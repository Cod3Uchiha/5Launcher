# 5Launcher — source baseline

This repository now starts from the upstream **GTA V Fuzzy Persian** project.

## Source

The complete upstream repository is tracked as a Git submodule in `source/`:

- Upstream: https://github.com/AmirPhpDeveloper/gta-v-fuzzy-persian
- Pinned commit: `4a11b860c3caa6c257dcb16c1b912775d27c496c`

Clone this repository with the source included:

```bash
git clone --recurse-submodules https://github.com/Cod3Uchiha/5Launcher.git
```

If you already cloned it:

```bash
git submodule update --init --recursive
```

The upstream project is a Persian localization and independent dubbing integration for GTA V Fuzzy Android. It is not the proprietary GTA V game source or the complete original Fuzzy launcher. Its upstream license and third-party notices remain in `source/`.

No mod manager, PC mod support, or additional launcher features are being added in this baseline.
