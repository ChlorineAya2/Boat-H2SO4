# Boat_H2SO4

**简体中文** · [English](README.en.md)

> **项目还在 Beta 测试，功能很不完善。** 现在的 Boat_H2SO4 还是个半成品，不要用正式产品的标准来评价它。
>
> 当前版本可能暂不支持光影。

Boat_H2SO4 是一款在 Android 手机上运行 Minecraft Java 版的简易启动器。后端引用了[Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher)和[PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher)。

## 以下是可以实现的，其实更倾向于演示：

- 下载游戏，创建和切换实例，检查并修复游戏文件。
- 安装模组加载器，为不同实例选择 Java 和渲染器。
- 调节内存和分辨率，用触屏和虚拟按键操作游戏。

目前只开放离线账号。可在 [Beta 1.15.1 发布页](https://github.com/ChlorineAya2/Boat-H2SO4/releases/tag/beta-1.15.1) 下载精简版或完整版。

## 测试前想说的：

1. **该项目借助 Codex 进行 AI 辅助开发**。 代码里难免还有疏漏，有些问题可能只会在特定手机或游戏版本上出现。

2. 我是高中老师，不是专业程序员。Boat 项目我已经弃坑很久了，这次回坑能投入的时间和精力也有限。遇到问题，建议先让 AI 帮忙排查。解决不了的，再到 [Issues](https://github.com/ChlorineAya2/Boat-H2SO4/issues) 留下手机型号、系统版本、游戏版本和复现步骤。等之后有空，会根据大家的反馈来改进。

## 引用的开源项目

| 用途 | 项目 |
| :--- | :--- |
| 启动器 | [Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher) · [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) |
| 游戏版本资料 | [Unlisted Versions of Minecraft](https://github.com/zkitefly/unlisted-versions-of-minecraft) |
| Java 运行环境 | [OpenJDK](https://github.com/openjdk/jdk) · [Caciocavallo](https://github.com/FCL-Team/caciocavallo17) |
| Android 端 Java 构建 | [FCL Android OpenJDK](https://github.com/FCL-Team/Android-OpenJDK-Build) · [PojavLauncher Android OpenJDK](https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch) |
| 渲染器 | [GL4ES](https://github.com/PojavLauncherTeam/gl4es) · [LTW](https://github.com/PojavLauncherTeam/LTW) · [MobileGlues](https://github.com/MobileGL-Dev/MobileGlues) |
| 图形与多媒体 | [LWJGL](https://github.com/LWJGL/lwjgl3) · [SDL](https://github.com/libsdl-org/SDL) · [SPIRV-Cross](https://github.com/KhronosGroup/SPIRV-Cross) |
| 音频 | [OpenAL Soft](https://github.com/kcat/openal-soft) |
| 原生代码调用与拦截 | [JNA](https://github.com/java-native-access/jna) · [ByteHook](https://github.com/bytedance/bhook) |
| 压缩与解压 | [XZ for Java](https://github.com/tukaani-project/xz-java) |
