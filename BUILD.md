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

## 上游源码

- [Fold Craft Launcher 1.3.5.5](https://github.com/FCL-Team/FoldCraftLauncher/tree/1.3.5.5)
- [PojavLauncher Gladiolus](https://github.com/PojavLauncherTeam/PojavLauncher/tree/gladiolus)
- [运行组件源码、摘要与第三方声明](licenses/RUNTIME-NOTICES.txt)
