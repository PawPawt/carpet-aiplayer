# 从源码构建 3.2.0+confirm.1

构建脚本使用 Windows 本机已经启动过的 Fabric 1.20.4 独立实例。脚本不会下载游戏、模组或模型。需要 Python 3.10 或更高版本和完整 JDK，Java 编译目标为 17。

## 准备环境

- 实例须包含 Fabric API、Fabric Carpet、Mod Menu 9.x，文件名能匹配脚本中的 `fabric-api-*.jar`、`*fabric-carpet-*.jar` 和 `*modmenu-*.jar`。
- Minecraft 根目录包含 `libraries` 和 `versions`。实例放在 `versions/<实例名>` 中，含 `mods`、与游戏 JAR 同名的 JSON 清单以及 `.fabric/remappedJars/minecraft-1.20.4-*/client-intermediary.jar`。
- 清单需含 `clientVersion` 和完整的 `libraries` 列表。只保留了继承关系的启动器清单无法直接使用。若缺少重映射缓存，先启动对应实例并进入主菜单，再退出游戏。


- 编译时需要 [Numen Fabric 1.20.4 0.1.7-beta](https://github.com/Dwinovo/minecraft-numen/releases/tag/v0.1.7-1.20.4-beta) 的原始 JAR。将它保存在实例的 mods 目录之外。脚本核对的 SHA-256 是 `98aa44d722253934e1f7334f0c4273341c132ea8d8a9b7b47a3e400c3f1be2d6`。Carpet 和 Mod Menu 用于编译其可选兼容接口。

## 构建

```powershell
python build.py --mc "<Minecraft 根目录>" --instance "<实例名>" --jdk "<JDK 根目录>" --upstream "<原版 Numen JAR 路径>"
```

生成文件为 `build/carpet-aiplayer-1.20.4-3.2.0+confirm.1.jar`，可用 `--output-dir` 指定其他目录。无需把 Numen 安装到游戏里。脚本不下载游戏和权重。

## 对应源代码

上游 [v0.1.7-1.20.4-beta 全部源代码](https://github.com/Dwinovo/minecraft-numen/tree/13d29b3ee0ab57006ce1931551dd200818476744) 与[固定提交归档](https://github.com/Dwinovo/minecraft-numen/archive/13d29b3ee0ab57006ce1931551dd200818476744.zip) 对应游戏和核心模块。本版基于该提交适配设置窗口、侧栏、输入栏、主题和对话排版。构建时改用 [修改后的界面源码](src/com/dwinovo/numen/api/client/) 及嵌套类，[客户端 Mixin](src/paipai/bridge/) 连接模型菜单、记忆入口和字体渲染。修改上游时可按上游说明重建 Fabric 版本，并将本仓库 build.py 里的输入校验值更新为自建 JAR 的实际 SHA-256 后重新组合。

[本项目代码](src/) 覆盖平台适配器，合并入口和服务声明。构建器分开两组 Lua 资源，跳过原包图标、贴图和独立模组清单，使用 [resources](resources/) 中的新资源。游戏内模型来源、任务规划、语音桥接和可选 Carpet 功能见 [paipai](src/paipai/)。运行时不依赖编译用的原包。仓库不含模型权重、登录凭据和游戏存档。
