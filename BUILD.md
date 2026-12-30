# 构建 Boat_H2SO4

在 Windows 上准备 PowerShell 7、JDK 25 和 Python 3.11 或更新版本。把 curl.exe、tar.exe、java、javac、jar、keytool 和 python 加入 PATH。在仓库根目录运行命令，建议使用较短路径。

## 完整版

    $env:BOAT_SLIM = '0'
    ./boat/setup.ps1

## 精简版

    $env:BOAT_SLIM = '1'
    ./boat/setup.ps1

输出文件是根目录的 Boat_H2SO4.apk。构建另一版本前请保存前一次的输出。安装过依赖后，仅修改界面可用 ./boat/build.ps1 重新构建。

首次构建需要访问 GitHub、Google 与 Maven Central。脚本会校验上游 APK 和构建工具的摘要。精简版构建也会下载运行包，用于生成文件清单及校验值。具体见[运行组件说明](boat/RUNTIMES.md)。

脚本会在本地生成测试签名。自行构建的 APK 使用不同签名，请备份游戏数据，避免直接卸载原应用。请勿上传私钥、账号或游戏数据。

## 源码目录与测试

应用源码位于 `boat/src/main/java/org/mcpel/launcher/h2so4/`。根包保留桌面入口 `LaunchHost`，应用 ID 不变。测试放在 `boat/src/test/java/` 下对应的包中。

| 子包 | 功能 |
| --- | --- |
| `app`、`home`、`account` | 应用初始化与语言、主页与抽屉、账号 |
| `instance`、`loader`、`content` | 实例管理、加载器安装与导出、模组与资源包 |
| `download`、`files`、`runtime` | 游戏文件下载与校验、系统文件选择、运行组件 |
| `game`、`settings`、`report` | 游戏界面与触控、设置、日志与崩溃报告 |

`boat/build.ps1` 调用 `boat/java_sources.py` 递归收集主源码，检查包名、路径与清单入口，在空目录中编译后打包。新增类时保持包名与文件夹一致即可。原生桥接类保留原有包名。

- 构建完整版后，在根目录准备好 `json.jar`，运行 `python boat/test.py` 执行本地测试。
- 运行 `python boat/source_zip.py Boat-source.zip` 按原目录结构导出源码和测试。请使用新的文件名。签名、APK、运行组件压缩包和编译缓存不会导出。

## 上游源码

- [Fold Craft Launcher 1.3.5.5](https://github.com/FCL-Team/FoldCraftLauncher/tree/1.3.5.5)
- [PojavLauncher Gladiolus](https://github.com/PojavLauncherTeam/PojavLauncher/tree/gladiolus)
- [运行组件源码、摘要与第三方声明](licenses/RUNTIME-NOTICES.txt)
