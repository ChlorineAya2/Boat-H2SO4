# Boat_H2SO4

**简体中文** · [English](README.en.md) · [Tiếng Việt](README.vi.md)

> **项目正在Beta测试，尚有未完善的地方，测试版将会持续更新。**
>
> 当前版本可能暂不支持光影。

Boat_H2SO4 是一款在 Android 手机和平板上运行 Minecraft Java 版的简易启动器。后端引用了[Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher)和[PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher)。

## 目前的主要功能

<!-- 每次发版时同步更新中、英、越三种语言的功能概览，具体改动和修复放在发布说明中。 -->

- **游戏安装与修复** — 下载 Minecraft Java 版，启动前检查游戏文件，也可以手动检查并修复缺失或损坏的文件。
- **实例管理** — 为不同玩法创建独立实例，分别管理存档、模组和资源包。可以切换游戏版本和模组加载器，也可以从实例详情页直接打开当前账号的游戏文件夹。
- **资源下载** — 从 Modrinth 下载模组、资源包和数据包。在实例管理中下载会自动匹配游戏版本和加载器，也可以从侧边栏进入通用下载页面，自由筛选。
- **资源搜索** — 支持中文搜索，按热度或更新时间排序。中文界面会显示可用的译名、原名和中文简介。新下载使用译名保存，已有文件只加译名备注。匹配外部文件时只向 Modrinth 提交 SHA-512 校验值。
- **模组与资源包管理** — 导入本地模组和资源包，按需启用或禁用模组。启动前会提示不兼容或缺少前置的模组，模组管理中可选择前置版本并安装。
- **存档与截图** — 导入存档，在原版 `backups` 目录备份和恢复世界，按存档管理数据包。Minecraft 1.20 起可直接启动到指定世界。截图支持预览、缩放和批量删除。
- **运行设置** — 在首页切换当前实例的 Java 和渲染器，查看优化模组提示。可调整游戏分辨率和启动参数，自动或手动分配内存。
- **触屏操作** — 切换九宫格十字键和摇杆，调整摇杆死区、跳跃、潜行和视角跟随，也可用陀螺仪转动视角。默认动作键跟随游戏键位设置。
- **按键布局** — 每个实例分别保存游戏内和菜单／物品栏方案。可在游戏中编辑、复制和吸附按键，检查重叠并测试输出。自定义键支持组合键、文本和快捷命令。启动器支持跨实例复制和 JSON 导入导出。
- **键盘与指针** — 长按悬浮按钮打开全键盘，使用系统输入法打字时，可用放大镜查看和点按输入框。菜单支持直接点按和触控板模式，也可导入 `.cur` 指针。

目前仅支持创建、切换和删除离线账号。可在 [Beta 1.19 发布页](https://github.com/ChlorineAya2/Boat-H2SO4/releases/tag/beta-1.19) 下载精简版或完整版。

## 测试前想说的：

1. **该项目借助 Codex 进行 AI 辅助开发**。 代码里难免还有疏漏，有些问题可能只会在特定手机或游戏版本上出现。

2. 我是高中老师，不是专业程序员。Boat 项目我已经弃坑很久了，这次回坑能投入的时间和精力也有限。遇到问题，建议先让 AI 帮忙排查。解决不了的，再到 [Issues](https://github.com/ChlorineAya2/Boat-H2SO4/issues) 留下手机型号、系统版本、游戏版本和复现步骤。等之后有空，会根据大家的反馈来改进。

## 引用的开源项目

| 用途 | 项目 |
| :--- | :--- |
| 启动器 | [Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher) · [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) |
| 资源翻译 | [MCDB](https://github.com/AstralNext/MCDB) · [MCIM Translate](https://github.com/mcmod-info-mirror/mcim-translate) |
| 游戏版本资料 | [Unlisted Versions of Minecraft](https://github.com/zkitefly/unlisted-versions-of-minecraft) |
| Java 运行环境 | [OpenJDK](https://github.com/openjdk/jdk) · [Caciocavallo](https://github.com/FCL-Team/caciocavallo17) |
| Android 端 Java 构建 | [FCL Android OpenJDK](https://github.com/FCL-Team/Android-OpenJDK-Build) · [PojavLauncher Android OpenJDK](https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch) |
| 渲染器 | [GL4ES](https://github.com/PojavLauncherTeam/gl4es) · [LTW](https://github.com/PojavLauncherTeam/LTW) · [MobileGlues](https://github.com/MobileGL-Dev/MobileGlues) |
| 图形与多媒体 | [LWJGL](https://github.com/LWJGL/lwjgl3) · [SDL](https://github.com/libsdl-org/SDL) · [SPIRV-Cross](https://github.com/KhronosGroup/SPIRV-Cross) |
| 音频 | [OpenAL Soft](https://github.com/kcat/openal-soft) |
| 原生代码调用与拦截 | [JNA](https://github.com/java-native-access/jna) · [ByteHook](https://github.com/bytedance/bhook) |
| 压缩与解压 | [XZ for Java](https://github.com/tukaani-project/xz-java) |

## 免责声明

> **Boat_H2SO4 是由社区发行的第三方 Minecraft 启动器，与 Mojang 或微软无关。**

| 游戏版本 | 启动器的作用 |
| :--- | :--- |
| **Java 版** | 帮助用户在线获取官方版本。本项目不包含或分发游戏本体，也不会在线获取经过修改的游戏资源。 |
| **基岩版** | 按包名启动手机上已安装的游戏，不验证安装来源，也不下载、分发或修改游戏。 |

- **模组加载器**是独立工具，本身不属于修改过的 Java 版游戏本体。
- **基岩版**建议通过 [Google Play](https://play.google.com/store/apps/details?id=com.mojang.minecraftpe) 安装官方版本。

### 开源协议

使用、修改或再分发本项目及其引用的开源组件时，请遵守[本项目的开源协议](LICENSE)和[各组件的许可条款](licenses/)，按要求保留版权声明、附上许可证并提供相应源码。
