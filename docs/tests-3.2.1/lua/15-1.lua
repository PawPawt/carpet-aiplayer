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
local plant=true
local chop=true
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
if not tree then print('AP_NO_TREE') return end
if wood=='dark_oak' then print('AP_GROUP') return end
local root=tree.pos
local goal=3
local rounds,total=0,0
print('AP_PIN:'..wood..':'..root.x..':'..root.y..':'..root.z..':'..box.p.x..':'..box.p.y..':'..box.p.z)
local function halt(reason) print('AP_ORCHARD:'..rounds..':'..total..':'..reason) end
local function tidy()
  pickup(log,9999)
  pickup(sap,9999)
  pickup('minecraft:stick',9999)
  if wood=='oak' then pickup('minecraft:apple',9999) end
end
do
  if rounds>0 then
    local waited=0
    while block(root)==sap do
      if waited>=80 then halt('WAIT') return end
      m.wait(4)
      waited=waited+4
      if waited%40==0 then tidy() end
    end
  end
  if block(root)~=log or not rooted(tree) then halt('ROOT') return end
  local axe=nil
  for _,it in ipairs(m.items()) do if it.item and it.item:match('_axe$') then axe=it break end end
  if not axe then halt('AXE') return end
  local before=boxcount(box.p,log)
  if before==nil then halt('BOX') return end
  if m.count(sap)==0 then pickup(sap,1) end
  if m.count(sap)==0 then
    if not supply or (boxcount(supply,sap) or 0)<1 then halt('SAP') return end
    m.take(supply,sap,1)
  end
  if m.count(sap)<1 then halt('SAP') return end
  m.hold(axe)
  m.dig({root})
  m.wait(0.65)
  if block(root)==log then halt('ROOT') return end
  for dy=1,12 do
    local p=pos(root,dy)
    if block(p)~=log then break end
    if not pcall(m.dig,{p}) then break end
  end
  tidy()
  -- Branch drops often land on the canopy. Wait for normal decay and scan again before depositing.
  for retry=1,18 do
    if not remaining(log) and not remaining(sap) and not remaining('minecraft:stick') then break end
    m.wait(8)
    tidy()
  end
  local held=m.count(log)
  if held==0 then halt('DROP') return end
  local moved=m.put(box.p,log,held)
  local after=boxcount(box.p,log)
  if not after or moved~=held or after-before~=held or m.count(log)~=0 then halt('BOX') return end
  total=total+held
  if block(root)~='minecraft:air' then halt('ROOT') return end
  m.use_block(pos(root,-1),{item=sap})
  if block(root)~=sap then halt('SEED') return end
  tidy()
  if remaining(log) or m.count(log)>0 or remaining(sap) then halt('DROP') return end
  for dy=1,12 do if block(pos(root,dy))==log then halt('ROOT') return end end
  rounds=rounds+1
  print('AP_ROUND:'..rounds..':'..held..':'..after)
end
halt(goal>0 and rounds>=goal and 'OK' or 'NEXT')
