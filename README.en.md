# Boat_H2SO4

[简体中文](README.md) · **English** · [Tiếng Việt](README.vi.md)

> **Boat_H2SO4 is in beta. Some features are still in development, and we’ll continue to release beta updates.**
>
> This version may not support shader packs yet.

Boat_H2SO4 is a simple launcher for playing Minecraft Java Edition on Android phones and tablets. Its backend uses code from [Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher) and [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher).

## Key features

<!-- Update all three README translations for each release. Keep individual changes and fixes in the release notes. -->

- **Installation and repair** — Download Minecraft Java Edition, check game files before launch, or run a manual check to repair missing or damaged files.
- **Instances** — Keep worlds, mods and resource packs separate for each setup. Switch game versions and mod loaders, or open the current account’s game folder directly from the instance details.
- **Resource downloads** — Download mods, resource packs and data packs from Modrinth. Start from an instance to match its game version and loader automatically, or open Downloads from the sidebar to choose your own filters.
- **Resource search** — Search in Chinese and sort by popularity or last update. The Chinese interface shows translated names and descriptions alongside original titles when available. Only new downloads use translated filenames. To identify imported files, Boat sends only SHA-512 hashes to Modrinth.
- **Mods and resource packs** — Import local files and enable or disable individual mods. The launcher flags incompatible mods and missing dependencies before launch. Choose and install dependency versions in the mod manager.
- **Worlds and screenshots** — Import worlds, back up and restore saves using Minecraft’s `backups` folder, and manage data packs per world. Launch directly into a world on Minecraft 1.20 and later. Preview, zoom and bulk-delete screenshots.
- **Runtime settings** — Switch Java and renderers on the home screen and check for optimization mods. Set resolution and launch arguments per instance. Allocate memory automatically or manually.
- **Touch controls** — Switch between a nine-zone D-pad and a joystick. Adjust the joystick dead zone, swap jump and sneak, and aim with touch or the gyroscope. Built-in actions follow the game's key bindings.
- **Layouts** — Each instance has separate layouts for gameplay and menus or inventory. Edit, copy and snap buttons in-game, check for overlaps and test output. Assign key combinations, text and quick commands. Copy layouts between instances or share them as JSON files in the launcher.
- **Keyboard and pointer** — Hold the floating button to open the full keyboard. Use the Android keyboard for text and a magnifier to read and tap text fields. Menus support direct touch, trackpad controls and custom `.cur` pointers.

You can create, switch and delete offline accounts. Online accounts are not yet available. Download the slim or full version from the [Beta 1.19 release page](https://github.com/ChlorineAya2/Boat-H2SO4/releases/tag/beta-1.19).

## A couple of things before you start testing

1. **I used Codex for AI-assisted development on this project.** I’ve probably missed a few things in the code. Some problems may only show up on certain phones or game versions.

2. I’m a high school teacher, not a professional programmer. I stopped working on Boat a long time ago. Now that I’m back, I still have limited time and energy for the project. If you run into a problem, please try asking AI for help first. If you’re still stuck, open an issue on [GitHub Issues](https://github.com/ChlorineAya2/Boat-H2SO4/issues) with your phone model, Android version, game version, and the steps to reproduce the problem. I’ll use your feedback to make improvements as time allows.

## Open-source projects used

| Purpose | Projects |
| :--- | :--- |
| Launchers | [Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher) · [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) |
| Resource translations | [MCDB](https://github.com/AstralNext/MCDB) · [MCIM Translate](https://github.com/mcmod-info-mirror/mcim-translate) |
| Game version data | [Unlisted Versions of Minecraft](https://github.com/zkitefly/unlisted-versions-of-minecraft) |
| Java runtime | [OpenJDK](https://github.com/openjdk/jdk) · [Caciocavallo](https://github.com/FCL-Team/caciocavallo17) |
| Java builds for Android | [FCL Android OpenJDK](https://github.com/FCL-Team/Android-OpenJDK-Build) · [PojavLauncher Android OpenJDK](https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch) |
| Renderers | [GL4ES](https://github.com/PojavLauncherTeam/gl4es) · [LTW](https://github.com/PojavLauncherTeam/LTW) · [MobileGlues](https://github.com/MobileGL-Dev/MobileGlues) |
| Graphics and multimedia | [LWJGL](https://github.com/LWJGL/lwjgl3) · [SDL](https://github.com/libsdl-org/SDL) · [SPIRV-Cross](https://github.com/KhronosGroup/SPIRV-Cross) |
| Audio | [OpenAL Soft](https://github.com/kcat/openal-soft) |
| Native calls and hooking | [JNA](https://github.com/java-native-access/jna) · [ByteHook](https://github.com/bytedance/bhook) |
| Compression and decompression | [XZ for Java](https://github.com/tukaani-project/xz-java) |

## Disclaimer

> **Boat_H2SO4 is a community-distributed third-party Minecraft launcher with no affiliation to Mojang or Microsoft.**

| Game edition | What the launcher does |
| :--- | :--- |
| **Java Edition** | Helps users download official versions. The project does not include or distribute the game itself or download modified game assets. |
| **Bedrock Edition** | Opens the game already installed on your phone by its Android package name. The launcher does not verify the installation source or download, distribute or modify the game. |

- **Mod loaders** are not themselves modified copies of Minecraft: Java Edition.
- **For Bedrock Edition**, we recommend installing the official version from [Google Play](https://play.google.com/store/apps/details?id=com.mojang.minecraftpe).

### Open-source licenses

When using, modifying or redistributing this project or its open-source components, follow the [project license](LICENSE) and [component licenses](licenses/), retaining copyright notices, including license texts and providing corresponding source code as required.
