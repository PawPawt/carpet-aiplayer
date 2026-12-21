-- aiplayer/order-v1
local m=minecraft
local function boxcount(p,id)
  local info=m.block(p)
  if not info or not info.inventories then return nil end
  local n=0
  for _,inv in ipairs(info.inventories) do
    for _,slot in ipairs(inv.items or {}) do
      if slot.item==id then n=n+slot.count end
    end
  end
  return n
end
local function remaining(id)
  for _,e in ipairs(m.entities("item",{radius=16})) do
    if e.item==id then return true end
  end
  return false
end
local function pickup(id,limit)
  local all=limit==9999
  for attempt=1,3 do
  if not all and m.count(id)>=limit then break end
  local any=false
  for _,e in ipairs(m.entities("item",{radius=16})) do
    if e.item==id and (all or m.count(id)<limit) then
      any=true
      local ok=pcall(m.walk,e)
      if ok then m.wait(0.45) end
    end
  end
  if not any then break end
  end
  return
end
local crop='minecraft:wheat'
local seed='minecraft:wheat_seeds'
local done=0
local harvested=0
for _,b in ipairs(m.find_blocks(crop,{radius=12,count=48})) do
  local p=b.pos
  local info=m.block(p)
  if info.name==crop and tonumber(info.properties.age)==7 then
    if done>=48 then break end
    m.dig({b})
    m.wait(0.45)
    if m.block(p).name=='minecraft:air' then
      harvested=harvested+1
      pickup('minecraft:wheat',9999)
      pickup(seed,9999)
      if m.count(seed)<1 then break end
      m.use_block({x=p.x,y=p.y-1,z=p.z},{item=seed})
      if m.block(p).name==crop then done=done+1 else break end
    end
  end
end
if remaining('minecraft:wheat') or remaining(seed) then print('AP_PARTIAL') end
print('AP_CROP:'..done..':'..harvested)
