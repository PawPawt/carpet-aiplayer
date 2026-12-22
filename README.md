# AIPlayer

在 Minecraft Java 1.20.4 中与伙伴对话。模型根据现场编写 Lua，通过 Numen 的游戏工具操作，依据回执决定下一步。

**[下载 3.2.5 · Fabric JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-3.2.5.jar)**　[使用说明](使用说明.md)　[任务实测与回执](docs/tests-3.2.5/)　[界面截图](docs/tests-3.2.0/)　[构建源码](BUILD.md)　[SHA-256](SHA256SUMS)

![聊天顶部切换模型与管理伙伴](docs/tests-3.2.0/Switch.png)

## 3.2.5 离开世界时停止任务

退出世界后，伙伴不再自动接着做上次的事。旧版留下的未完成任务会被忽略，已发生的物品和方块变化保留。游戏内可用 `/ai stop` 停止当前任务。

保持由模型现场编写 Lua，保留 Numen 工具和接口文档。3.2.4 的两组本地 7B 林场测试都未完成一轮，其中一次挖到了树下的泥土。本次更新只修改退出行为，林场循环仍不适合无人值守。详见[实测记录](docs/tests-3.2.5/)。

## 单人世界的操作权限

默认使用游戏原权限。希望伙伴自行完成交付等操作时，可以按[使用说明](使用说明.md)开启本实例的全允许预设。该选项包含攻击、破坏方块和执行命令，也影响语音输入。可关闭并恢复原有设置。

## 开始使用

1. 使用 Java 17+、Minecraft 1.20.4、Fabric Loader 0.18.1+ 和 [Fabric API](https://modrinth.com/mod/fabric-api)。退出游戏，把 3.2.5 的 JAR 放进实例的 `mods` 目录。**不要同时安装独立版 Numen、旧版 carpet-aiplayer 或 carpet-companion**。保留原配置和存档。
2. 点击聊天顶部的模型名即可切换所有伙伴共用的模型。点击「踢出」并确认，当前 AI 伙伴会下线，之后可在原处点击「召回」。游戏内输入 `/ai settings` 或通过 [Mod Menu](https://modrinth.com/mod/modmenu) 打开设置。选择本地 Qwen、Codex 登录或原版模型接口。模型和本地语音运行组件需另外准备，详见[使用说明](使用说明.md)。联网模型会收到对话和相关游戏状态，可能消耗额度。
3. 在按键设置中找到伙伴列表，召唤并选中伙伴。用 `@AI` 发送任务，按住 V 说话或按 J 开关连续对话，实际以绑定为准。输入 `/ai stop` 停止。请先检查权限提示再批准操作。
4. [Carpet](https://modrinth.com/mod/carpet) 可选。使用旧版 `/ai spawn` 或 `/player` 假人功能时安装 1.4.128 及以上的对应版本。

## 版本下载

| 版本 | 安装文件 | 源码与说明 | 主要变化 |
| --- | --- | --- | --- |
| 3.2.5 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-3.2.5.jar) | [源码](src/) · [说明](使用说明.md) | 退出时中断任务，重新加入不再自动续做。 |
| 3.2.4 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-3.2.4.jar) | [源码](https://github.com/PawPawt/carpet-aiplayer/tree/a69a89b/src) · [说明](https://github.com/PawPawt/carpet-aiplayer/blob/a69a89b/使用说明.md) | 由模型现场编写 Lua，单人世界保存任务目标、现场快照和最近工具回执。 |
| 3.2.3 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-3.2.3.jar) | [源码](https://github.com/PawPawt/carpet-aiplayer/tree/92e717a/src) · [说明](https://github.com/PawPawt/carpet-aiplayer/blob/92e717a/使用说明.md) | 任务队列取消四步上限，支持重复技能、遇阻调整和本地单人存档续做。 |
| 3.2.2 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-3.2.2.jar) | [源码](https://github.com/PawPawt/carpet-aiplayer/tree/a1b70a5/src) · [说明](https://github.com/PawPawt/carpet-aiplayer/blob/a1b70a5/使用说明.md) | 支持看守、追问、库存目标、暂停恢复和补做木斧。可组合收割和取货，逐步核对执行结果。 |
| 3.2.1 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-3.2.1.jar) | [源码](https://github.com/PawPawt/carpet-aiplayer/tree/9c520e935f7056b20750677e246b3c85c99f2431/src/) · [说明](https://github.com/PawPawt/carpet-aiplayer/blob/9c520e935f7056b20750677e246b3c85c99f2431/使用说明.md) | 合并模型确认框，修复原木存箱、分散拾取、定量交付及语音坐标。 |
| 3.2.0 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-3.2.0.jar) | [源码](https://github.com/PawPawt/carpet-aiplayer/tree/50b427964ee61bb29cad663b2b4fabd7927bcc4f/src/) · [说明](https://github.com/PawPawt/carpet-aiplayer/blob/50b427964ee61bb29cad663b2b4fabd7927bcc4f/使用说明.md) | 聊天中切换模型、踢出和召回 AI 伙伴，整合设置，重做字体和明暗主题。 |
| 3.1.0 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-3.1.0.jar) | [源码](https://github.com/PawPawt/carpet-aiplayer/tree/e5c4017dd83710dd4b16024fd011a0899552ab6c/src/) · [说明](https://github.com/PawPawt/carpet-aiplayer/tree/e5c4017dd83710dd4b16024fd011a0899552ab6c/使用说明.md) | 合并伙伴和 Lua，支持三种模型来源、SenseVoice 与 Serena，Fabric ID 为 `aiplayer`。 |
| 2.2.1 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-2.2.1.jar) | [源码](versions/2.2.1/src/) · [说明](versions/2.2.1/使用说明.md) | 增加四种本地神经音色、语速选择和试听，支持系统语音回退。 |
| 2.2.0 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-2.2.0.jar) | [源码](versions/2.2.0/src/) · [说明](versions/2.2.0/使用说明.md) | 支持连续语音对话，在聊天栏显示识别结果与回复，支持语音确认。 |
| 2.1.0 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-2.1.0.jar) | [源码](versions/2.1.0/src/) · [说明](versions/2.1.0/使用说明.md) | 加入模型选择菜单、分片下载、CUDA 检测和语音识别。 |
| 2.0.1 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-2.0.1.jar) | [源码](versions/2.0.1/src/) · [说明](versions/2.0.1/使用说明.md) | 调整 Carpet 召唤位置、半砖落脚和行走。 |
| 2.0.0 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-2.0.0.jar) | [源码](versions/2.0.0/src/) · [说明](versions/2.0.0/使用说明.md) | 改用 carpet-aiplayer 名称，加入多步骤任务、寻路、生产与仓库操作。 |
| 1.0.0 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-companion-1.20.4-1.0.0.jar) | [源码](versions/1.0.0/src/) · [说明](versions/1.0.0/使用说明.md) | 早期版本 carpet-companion，提供聊天、Carpet 假人控制和伐木。 |

## 来源与许可

本项目是独立的社区改版，整合了 Dwinovo 的 [Numen 0.1.7-beta · 源码与构建脚本](https://github.com/Dwinovo/minecraft-numen/tree/13d29b3ee0ab57006ce1931551dd200818476744)。公开版使用重新绘制的图标与贴图。上游代码许可为 [LGPL-3.0-only](LICENSE)，相关 [GPL 文本](COPYING)、[改动与出处](resources/NOTICE-carpet-aiplayer.txt)、[Lua 许可](docs/LICENSE_numen-lua.txt) 和 [上游素材说明](docs/LICENSE-ASSETS_numen.txt) 随仓库保留。第三方库与服务商标志沿用各自条款。
