for i,e in ipairs(minecraft.entities("item",{radius=16})) do
  if i>16 then break end
  print("DROP:"..i..":"..e.item..":"..e.count)
end
local m=minecraft
local boxes=m.find_blocks("chest","barrel",{radius=16,count=12})
for i,b in ipairs(boxes) do
  local a=m.block(b.pos)
  for _,v in ipairs(a.inventories or {}) do
    for _,s in ipairs(v.items or {}) do
      print("STOCK:"..i..":"..s.item..":"..s.count)
    end
  end
  print("BOX:"..i..":"..b.pos.x..":"..b.pos.y..":"..b.pos.z)
end
if m.find_block("crafting_table") then print("TABLE_PRESENT") end
print("SCAN_END")
