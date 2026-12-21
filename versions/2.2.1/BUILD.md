# 从源码构建 2.2.1

构建脚本使用 Windows 本机已经启动过的 Fabric 1.20.4 独立实例。脚本不会下载游戏、模组或模型。需要 Python 3.10 或更高版本和完整 JDK，Java 编译目标为 17。

## 准备环境

- 实例须包含 Fabric API、Fabric Carpet、Mod Menu 9.x，文件名能匹配脚本中的 `fabric-api-*.jar`、`*fabric-carpet-*.jar` 和 `*modmenu-*.jar`。
- Minecraft 根目录包含 `libraries` 和 `versions`。实例放在 `versions/<实例名>` 中，含 `mods`、与游戏 JAR 同名的 JSON 清单以及 `.fabric/remappedJars/minecraft-1.20.4-*/client-intermediary.jar`。
- 清单需含 `clientVersion` 和完整的 `libraries` 列表。只保留了继承关系的启动器清单无法直接使用。若缺少重映射缓存，先启动对应实例并进入主菜单，再退出游戏。

## 构建

在含 `build.py` 的目录中运行以下 PowerShell 命令。将三个占位符替换为实际值。JDK 路径指向包含 `bin` 的目录。

```powershell
python build.py --mc "<Minecraft 根目录>" --instance "<实例名>" --jdk "<JDK 根目录>"
```

生成的文件为 `build/carpet-aiplayer-1.20.4-2.2.1.jar`。可用 `--output-dir` 指定其他目录。脚本不会把文件自动安装到游戏里。如要安装，请先退出游戏，移走同类旧版 JAR，再将生成的文件放入实例的 `mods` 目录。运行与可选功能见 [使用说明](使用说明.md)。

可选的 Kokoro 语音程序单独构建，详见 [语音程序说明](../../voice-runtime/运行程序说明.md)。该程序和声库不会打入模组 JAR。
