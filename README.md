# AIPlayer

在 Minecraft Java 1.20.4 里，用中文或语音给伙伴下达任务。伙伴能用 Lua 查询背包和附近容器，按配方取料、捡掉落物、合成，再把成品交给你。

**[下载 3.2.1 · Fabric JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-3.2.1.jar)**　[使用说明](使用说明.md)　[任务实测与 Lua](docs/tests-3.2.1/)　[界面截图](docs/tests-3.2.0/)　[构建源码](BUILD.md)　[SHA-256](SHA256SUMS)

![聊天顶部切换模型与管理伙伴](docs/tests-3.2.0/Switch.png)

## 循环树场

选中一个伙伴，切到本地模式，在一棵已经长大的金合欢旁放箱子，准备好斧头、备用树苗和空余背包格。推荐安装 FallingTree 并启用潜行砍树。

- **指定轮数**　「砍金合欢树，把原木放进箱子并种上树苗，等长大再砍，重复这个过程三轮。」
- **持续工作**　「一直循环砍金合欢树，把原木存进箱子并补种树苗。」
- **停止**　在游戏里输入 `/ai stop`。

伙伴会认准开始时的树位与箱子，逐轮检查存入数量和原地补种。没有备用树苗时保留现有树木。掉落物卡在树冠上时会等待并重试，若仍未收齐则报告中断。指定轮数支持 1 至 100 轮。等待单棵树超过约 30 分钟、伙伴下线、游戏退出或执行器中断时，任务可能停止。请保持树场区块加载，未实现跨存档重启自动续跑。

## 开始使用

1. 使用 Java 17+、Minecraft 1.20.4、Fabric Loader 0.18.1+ 和 [Fabric API](https://modrinth.com/mod/fabric-api)。退出游戏，把 3.2.1 的 JAR 放进实例的 `mods` 目录。**不要同时安装独立版 Numen、旧版 carpet-aiplayer 或 carpet-companion**。保留原配置和存档。
2. 点击聊天顶部的模型名即可切换所有伙伴共用的模型。点击「踢出」并确认，当前 AI 伙伴会下线，之后可在原处点击「召回」。游戏内输入 `/ai settings` 或通过 [Mod Menu](https://modrinth.com/mod/modmenu) 打开设置。选择本地 Qwen、Codex 登录或原版模型接口。模型和本地语音运行组件需另外准备，详见[使用说明](使用说明.md)。联网模型会收到对话和相关游戏状态，可能消耗额度。
3. 在按键设置中找到伙伴列表，召唤并选中伙伴。用 `@AI` 发送任务，按住 V 说话或按 J 开关连续对话，实际以绑定为准。输入 `/ai stop` 停止。请先检查权限提示再批准操作。
4. [Carpet](https://modrinth.com/mod/carpet) 可选。使用旧版 `/ai spawn` 或 `/player` 假人功能时安装 1.4.128 及以上的对应版本。

## 3.2.1 任务与模型确认框

保留 `3.2.0+confirm.1` 的确认框。切换到联网模型、下载模型之前可以先取消。使用本地模式时，常见指令会直接生成受权限约束的 Lua。查箱子时先读取方块详情，取货或合成后检查交付结果。背包满了会提示交付未确认。

试试「砍一棵金合欢树，把原木存进箱子，然后补种树苗」或「从箱子里取出三块铁锭交给我」。请在树旁准备树苗和斧头。语音报坐标时说「去坐标，横坐标负五十，高度一百一十六，纵坐标七十一，绕开墙」。[查看测试范围和限制](docs/tests-3.2.1/)

## 3.1.0 实测任务 · [测试记录及 Lua](docs/tests-3.1.0/)

> @AI 帮我做一把石镐、一个箱子和四根火把，木料和石料在附近箱子里，煤炭掉在地上，自己捡起来用，做好都交给我。别动钻石。

在隔离单人世界里，空背包伙伴捡起煤炭，从两个箱子取出 4 块原木和 3 块圆石。玩家收到石镐、箱子和 4 根火把，两箱的 3 颗和 2 颗钻石原样保留。测试端对三种成品分别批准一次交付。明确的制作订单使用本地配方规划，其他任务能否完成取决于模型、材料、路径和权限。

## 版本下载

| 版本 | 安装文件 | 源码与说明 | 主要变化 |
| --- | --- | --- | --- |
| 3.2.1 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-3.2.1.jar) | [源码](src/) · [说明](使用说明.md) | 合并模型确认框，修复原木存箱、分散拾取、定量交付及语音坐标。 |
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
