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
local wood='acacia'
local limit=0
local plant=false
local chop=false
local function id(s) return 'minecraft:'..wood..'_'..s end
local function pos(p,dy) return {x=p.x,y=p.y+dy,z=p.z} end
local function block(p) return m.block(p).name end
local function rooted(b)
  local p=b.pos
  local soil=block(pos(p,-1))
  if soil~='minecraft:dirt' and soil~='minecraft:grass_block' and soil~='minecraft:podzol' and soil~='minecraft:rooted_dirt' then return false end
  if block(pos(p,1))~=b.name then return false end
  local leaves=b.name:gsub('_log$','_leaves')
  for _,leaf in ipairs(m.find_blocks(leaves,{radius=20,count=192})) do
    local l=leaf.pos
    if l.y>=p.y+2 and l.y<=p.y+12 and math.abs(p.x-l.x)<=3 and math.abs(p.z-l.z)<=3 then return true end
  end
  return false
end
local tree=nil
if chop then
  local logs
  if wood=='' then
    logs=m.find_blocks('oak_log','spruce_log','birch_log','acacia_log','cherry_log','dark_oak_log','jungle_log','mangrove_log',{radius=16,count=96})
  else logs=m.find_blocks(id('log'),{radius=16,count=96}) end
  for _,b in ipairs(logs) do
    if rooted(b) then
      tree=b
      wood=b.name:match('minecraft:(.+)_log')
      break
    end
  end
end
if not wood or wood=='' then print('AP_NO_TREE') return end
local log=id('log')
local sap=wood=='mangrove' and id('propagule') or id('sapling')
local box=nil
local supply=nil
for _,b in ipairs(m.find_blocks('chest','barrel',{radius=16,count=16})) do
  local n=boxcount(b.pos,log)
  if n~=nil then
    if not box or n>0 and box.n==0 then box={p=b.pos,n=n} end
    if not supply and (boxcount(b.pos,sap) or 0)>0 then supply=b.pos end
  end
end
if not box then print('AP_NO_BOX') return end
local function need() return limit==0 or m.count(log)<limit end
if need() then pickup(log,limit==0 and 9999 or limit) end
local replanted=0
if tree and need() and block(tree.pos)==log then
  if plant and wood=='dark_oak' then print('AP_GROUP') return end
  if plant and m.count(sap)==0 and not supply then print('AP_SAPLING') return end
  local axe=nil
  for _,it in ipairs(m.items()) do if it.item and it.item:match('_axe$') then axe=it break end end
  if axe then m.hold(axe) end
  m.dig({tree})
  m.wait(0.55)
  if block(tree.pos)==log then print('AP_BLOCKED') return end
  for dy=1,12 do
    local nextpos=pos(tree.pos,dy)
    if block(nextpos)~=log then break end
    local ok=pcall(m.dig,{nextpos})
    if not ok then break end
  end
  pickup(log,9999)
  if plant then
    pickup(sap,9999)
    if m.count(sap)==0 and supply then m.take(supply,sap,1) end
    if m.count(sap)>0 and block(tree.pos)=='minecraft:air' then
      local ok=pcall(m.use_block,pos(tree.pos,-1),{item=sap})
      if ok and block(tree.pos)==sap then replanted=1 end
    end
  end
end
if tree then
  pickup(log,9999)
  pickup(sap,9999)
end
local missed=remaining(log) or (plant and remaining(sap))
if tree then
  for dy=1,12 do
    if block(pos(tree.pos,dy))==log then missed=true break end
  end
end
local amount=m.count(log)
if limit>0 then amount=math.min(amount,limit) end
if amount<1 then print('AP_NO_TREE') return end
local before=boxcount(box.p,log)
if before==nil then print('AP_NO_BOX') return end
local held=m.count(log)
local moved=m.put(box.p,log,amount)
local after=boxcount(box.p,log)
if after==nil or moved~=amount or after-before~=amount or held-m.count(log)~=amount then print('AP_CHANGED') return end
if missed then print('AP_PARTIAL') end
print('AP_LOG:'..amount..':'..replanted..':'..limit..':'..(plant and 1 or 0))
