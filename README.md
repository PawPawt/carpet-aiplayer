# AIPlayer

在 Minecraft Java 1.20.4 里，用中文或语音给伙伴下达任务。伙伴能用 Lua 查询背包和附近容器，按配方取料、捡掉落物、合成，再把成品交给你。

**[下载 3.2.3 · Fabric JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-3.2.3.jar)**　[使用说明](使用说明.md)　[任务实测与回执](docs/tests-3.2.3/)　[界面截图](docs/tests-3.2.0/)　[构建源码](BUILD.md)　[SHA-256](SHA256SUMS)

![聊天顶部切换模型与管理伙伴](docs/tests-3.2.0/Switch.png)

## 3.2.3 可以一次交代多件事

在单人世界选择本地模型，试着说「从箱子里拿一块铁锭、两块金锭、三块铜锭、四个苹果、五个面包、六根木棍，全部交给我」。伙伴可以重复调用技能，执行队列没有固定步数上限。取货时会核对已拿到的数量。近处缺货时，模型可以换一个搜索范围。

退出世界后，未完成的本地技能队列和循环林场会在同一玩家、伙伴与维度就绪时自动恢复。用 `/ai stop` 结束选中伙伴的工作并清除续做记录。[查看测试方法、实测结果和适用范围](docs/tests-3.2.3/)

## 3.2.2 可以接着上句话安排工作

切到本地模式，在同一位伙伴的对话里说「你就在这里守着这些树」。想开始工作时接着说「长出来就砍掉，再种上」。如果需要存箱，直接说「收集原木，放箱子，再种上，一直循环」。要临时叫回伙伴，说「先别砍了，过来一下」，回来后说「行了，你接着干吧」。`/ai stop` 会清除这份任务。

「木头够两箱就停」会让伙伴追问单箱或双箱。一次照看一个树位。库存按附近箱子和木桶里已有的原木计算，达到目标后本轮收尾。详见[对话示例和适用条件](使用说明.md)。

本地 Qwen 会根据原话和伙伴的树场状态选择技能、排列执行顺序。比如「把小麦收了再种，捡地上的原木放进箱子，最后拿三块铁锭给我」。带有「本地模型规划」的任务会逐步调用 Lua。伙伴核对回执后才继续，缺货、没找到掉落物或作物未熟时会报告进度。[查看实测和失败样例](docs/tests-3.2.2/)

## 循环树场

选中一个伙伴，切到本地模式，在一棵已经长大的金合欢旁放箱子，准备好斧头、备用树苗和空余背包格。推荐安装 FallingTree 并启用潜行砍树。

- **指定轮数**　「砍金合欢树，把原木放进箱子并种上树苗，等长大再砍，重复这个过程三轮。」
- **持续工作**　「一直循环砍金合欢树，把原木存进箱子并补种树苗。」
- **停止**　在游戏里输入 `/ai stop`。

伙伴会认准开始时的树位与箱子，逐轮检查存入数量和原地补种。没有备用树苗时保留现有树木。掉落物卡在树冠上时会等待并重试。若观察到的原木仍有缺失，伙伴会报出未核实的数量，存好已捡到的原木并补种，继续下一轮。库存仅按实物统计。指定轮数支持 1 至 100 轮，单棵树等待超过约 30 分钟会暂停。持续循环没有这个等待上限。伙伴下线、游戏退出、缺少必需材料或执行器中断仍可能使工作停止。请保持树场区块加载，未实现跨存档重启自动续跑。

完成第一遍拾取后，伙伴还会把现场数据交给本地模型，决定再找一次、等树叶掉落再捡，或按实收补种并继续。执行记录中的「本地模型决策」会显示所选动作、已捡数、可见数和寻路失败数。可以用实例内的 `config/carpet-aiplayer/forest-preference.txt` 表达自己的偏好。

## 单人世界的操作权限

默认使用游戏原权限。希望伙伴自行完成交付等操作时，可以按[使用说明](使用说明.md)开启本实例的全允许预设。该选项包含攻击、破坏方块和执行命令，也影响语音输入。可关闭并恢复原有设置。

## 开始使用

1. 使用 Java 17+、Minecraft 1.20.4、Fabric Loader 0.18.1+ 和 [Fabric API](https://modrinth.com/mod/fabric-api)。退出游戏，把 3.2.3 的 JAR 放进实例的 `mods` 目录。**不要同时安装独立版 Numen、旧版 carpet-aiplayer 或 carpet-companion**。保留原配置和存档。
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
| 3.2.3 | [下载 JAR](https://github.com/PawPawt/carpet-aiplayer/raw/refs/heads/main/downloads/carpet-aiplayer-1.20.4-3.2.3.jar) | [源码](src/) · [说明](使用说明.md) | 任务队列取消四步上限，支持重复技能、遇阻调整和本地单人存档续做。 |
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
