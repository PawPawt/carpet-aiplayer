# carpet-aiplayer

在 Minecraft Java 1.20.4 的单人世界里，用中文聊天或语音指挥 Carpet 假人 MC_GPT。可以让它跟随你、收割附近成熟的作物，或先为需要的物品列出任务计划。

**[下载 2.2.1 · Fabric](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-2.2.1.jar)**　[使用说明](使用说明.md)　[本地模型与语音安装](../../setup/README.md)　[源码构建](BUILD.md)　[文件校验](../../SHA256SUMS)

![2.2.1 的模型选择、推理设备和语音设置](../../docs/model-menu.png)

## 第一次使用

1. 准备 Windows、Java 17 或更高版本和 Minecraft **1.20.4 Fabric**。安装对应的 [Fabric API](https://modrinth.com/mod/fabric-api)、[Carpet](https://modrinth.com/mod/carpet)（1.4.128 或以上）和 [Mod Menu](https://modrinth.com/mod/modmenu)（9.x，用于打开配置）。
2. 退出游戏，把一个版本的 JAR 放进实例的 `mods` 文件夹。升级时移走旧版，包括早期的 `carpet-companion`。保留 `config` 文件夹。
3. 想全程离线，请在第一次提问前把模组菜单设为「仅本地」，或进世界后先输入 `/ai offline`。内置规则不依赖大模型。需要自由对话时，先按[安装指南](../../setup/README.md)准备推理程序，再从模组菜单下载模型并点击「实测」。
4. 在单人世界输入 `/ai spawn` 召唤假人，需有 Carpet 的 `/player` 权限。输入 `@AI 跟着我`，或在配置里启用语音，回到世界按 **V** 开始对话。看见「正在听」再说话。再次按 V 停止收音。
5. 用 `/ai status` 查看状态，`/ai stop` 停止任务，`/ai dismiss` 让假人下线。关闭语音不会自动停止任务。已使用的材料和已挖掘的方块不会回滚。

**联网和隐私**　未开启「仅本地」时，部分 AI 消息可能使用本机登录的 Codex 账号并消耗额度。`/ai online` 恢复本地优先、必要时调用云端。模型下载需要网络。语音转写和回复可能出现在游戏日志中，请勿输入密码、密钥或验证码。

## 能做什么

| 想做的事 | 可以这样说或输入 |
| --- | --- |
| 让假人靠近 | `@AI 跟着我` |
| 在农场收获 | `@AI 帮我收庄稼` |
| 等树长大再伐木 | `@AI 等树长大再砍掉并捡起来` |
| 先看任务计划 | `/ai plan 麻烦帮我想个办法备好一把铁斧给我` |

![本机模型将铁斧需求转换为待确认任务](../../docs/planning.png)

计划只会调用模组已经支持的动作。实际成败取决于可达的地形、工具、物资和已加载区块。需要确认时先看清提示，再决定是否执行。建议在备份过的单人世界里试用。

## 全部版本

| 版本 | 安装文件 | 源码与说明 | 主要变化 |
| --- | --- | --- | --- |
| 2.2.1 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-2.2.1.jar) | [源码](./src/) · [说明](./使用说明.md) | 增加四种本地神经音色、语速选择和试听，支持系统语音回退。 |
| 2.2.0 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-2.2.0.jar) | [源码](../../versions/2.2.0/src/) · [说明](../../versions/2.2.0/使用说明.md) | 支持连续语音对话，在聊天栏显示识别结果与回复，支持语音确认。 |
| 2.1.0 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-2.1.0.jar) | [源码](../../versions/2.1.0/src/) · [说明](../../versions/2.1.0/使用说明.md) | 加入模型选择菜单、分片下载、CUDA 检测和语音识别。 |
| 2.0.1 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-2.0.1.jar) | [源码](../../versions/2.0.1/src/) · [说明](../../versions/2.0.1/使用说明.md) | 调整 Carpet 召唤位置、半砖落脚和行走。 |
| 2.0.0 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-2.0.0.jar) | [源码](../../versions/2.0.0/src/) · [说明](../../versions/2.0.0/使用说明.md) | 改用 carpet-aiplayer 名称，加入多步骤任务、寻路、生产与仓库操作。 |
| 1.0.0 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-companion-1.20.4-1.0.0.jar) | [源码](../../versions/1.0.0/src/) · [说明](../../versions/1.0.0/使用说明.md) | 早期版本 carpet-companion，提供聊天、Carpet 假人控制和伐木。 |

本目录是 2.2.1 的源码。历史源码保存在 [versions](../../versions/)，六个安装文件均可在 [downloads](../../downloads/) 找到。仓库不包含 Minecraft 客户端、账号、玩家存档或大模型权重。

## 验证范围

在带 45 个模组的独立 Fabric 1.20.4 测试实例中，2.2.0 通过 10 项检查，2.2.1 通过 18 项检查。两版均以 Qwen2.5-7B Q4_K_M 在 RTX 5080 上加载 29/29 层，完成本地问答并生成铁斧任务计划。语音测试使用预录输入和静音输出，2.2.1 另外验证了切换音色、保存设置和生成 24 kHz 语音。铁斧示例测到待确认阶段。其他显卡、实体麦克风和所有合成路径未逐一验证。
