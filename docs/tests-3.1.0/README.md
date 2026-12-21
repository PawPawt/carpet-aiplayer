# 3.1.0 游戏测试

公开版 JAR 的 SHA-256 为 `682ae038b10b90a5c1fc4b9bdbb0209de72a75ce6ccfb1683889a1a149b2def1`。在隔离的 Minecraft 1.20.4 单人试玩世界内测试。下面是实际提交给游戏的 Lua 和服务端库存检查结果。检查程序只对指定成品逐项允许一次交付。

两组测试均验证仅加载 aiplayer，未加载独立 numen 或 numen_minecraft。附加测试探针不计入模组数量。按键菜单、伙伴召唤、8 段合成语音与 1 段静音、Serena 语音合成通过。未验证真实麦克风、联网模型和多人服务器。

## Fabric API 与主模组

[查询物资](minimal-1.lua) · [合成和交付](minimal-2.lua)

```text
OK single mod
aiplayer only, carpet=false
OK /ai settings from chat
Empty companion inventory confirmed true
SETUP chest+8: 4 oak_log, 3 diamond; chest-8: 3 cobblestone, 1 coal, 2 diamond; owner and bot goals=0
TEST OWNER allow once drop stone_pickaxe x1
TEST OWNER allow once drop chest x1
TEST OWNER allow once drop torch x4
server verified delivery=1 stone_pickaxe,1 chest,4 torches, both boxes retain 3+2 diamonds
PASS failures=0
```

## 45 个模组的整合包

[查询物资](pack-1.lua) · [合成和交付](pack-2.lua) · [坐标查询](pack-3.lua)

```text
OK single mod
aiplayer only, carpet=true
OK real inference CUDA · RTX 5080 · 29/29 层
OK /ai settings from chat
Empty companion inventory confirmed true
SETUP chest+8: 4 oak_log, 3 diamond; chest-8: 3 cobblestone, 2 diamond; only coal is on ground; owner and bot goals=0
PICKUP entity removed, bot coal=1 player coal=0
TEST OWNER allow once drop stone_pickaxe x1
TEST OWNER allow once drop chest x1
TEST OWNER allow once drop torch x4
server verified delivery=1 stone_pickaxe,1 chest,4 torches, both boxes retain 3+2 diamonds
PASS failures=0
```

交付后，Qwen2.5 7B 生成了读取坐标的 Lua，游戏执行一次后返回实际坐标。
