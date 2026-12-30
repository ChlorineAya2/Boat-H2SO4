# Boat_H2SO4

[简体中文](README.md) · **English**

> **Boat_H2SO4 is still in beta, and many features are incomplete.** It’s a work in progress, so please don’t judge it by the standards of a finished product.
>
> This version may not support shader packs yet.

Boat_H2SO4 is a simple launcher for playing Minecraft Java Edition on Android phones. Its backend uses code from [Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher) and [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher).

## What you can try so far

For now, think of these features as a demo.

- Download the game, create and switch between instances, and check and repair game files.
- Install mod loaders and choose a Java runtime and renderer for each instance.
- Adjust memory allocation and resolution, and play using touch controls and virtual buttons.

Only offline accounts are available for now. You can download the slim or full version from the [Beta 1.15.1 release page](https://github.com/ChlorineAya2/Boat-H2SO4/releases/tag/beta-1.15.1).

## A couple of things before you start testing

1. **I used Codex for AI-assisted development on this project.** I’ve probably missed a few things in the code. Some problems may only show up on certain phones or game versions.

2. I’m a high school teacher, not a professional programmer. I stopped working on Boat a long time ago. Now that I’m back, I still have limited time and energy for the project. If you run into a problem, please try asking AI for help first. If you’re still stuck, open an issue on [GitHub Issues](https://github.com/ChlorineAya2/Boat-H2SO4/issues) with your phone model, Android version, game version, and the steps to reproduce the problem. I’ll use your feedback to make improvements as time allows.

## Open-source projects used

| Purpose | Projects |
| :--- | :--- |
| Launchers | [Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher) · [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) |
| Game version data | [Unlisted Versions of Minecraft](https://github.com/zkitefly/unlisted-versions-of-minecraft) |
| Java runtime | [OpenJDK](https://github.com/openjdk/jdk) · [Caciocavallo](https://github.com/FCL-Team/caciocavallo17) |
| Java builds for Android | [FCL Android OpenJDK](https://github.com/FCL-Team/Android-OpenJDK-Build) · [PojavLauncher Android OpenJDK](https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch) |
| Renderers | [GL4ES](https://github.com/PojavLauncherTeam/gl4es) · [LTW](https://github.com/PojavLauncherTeam/LTW) · [MobileGlues](https://github.com/MobileGL-Dev/MobileGlues) |
| Graphics and multimedia | [LWJGL](https://github.com/LWJGL/lwjgl3) · [SDL](https://github.com/libsdl-org/SDL) · [SPIRV-Cross](https://github.com/KhronosGroup/SPIRV-Cross) |
| Audio | [OpenAL Soft](https://github.com/kcat/openal-soft) |
| Native calls and hooking | [JNA](https://github.com/java-native-access/jna) · [ByteHook](https://github.com/bytedance/bhook) |
| Compression and decompression | [XZ for Java](https://github.com/tukaani-project/xz-java) |
