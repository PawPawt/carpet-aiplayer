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
local id='minecraft:iron_ingot'
local n=3
local moved=0
for _,b in ipairs(m.find_blocks('chest','barrel',{radius=16,count=16})) do
  local have=boxcount(b.pos,id) or 0
  if have>0 and moved<n then
    local amount=math.min(n-moved,have)
    local before=m.count(id)
    m.take(b.pos,id,amount)
    moved=moved+math.min(amount,math.max(0,m.count(id)-before))
  end
end
if moved<n then print('AP_SHORT:'..moved..':'..n) return end
local owner=m.owner()
if not owner.online then print('AP_OFFLINE') return end
m.walk(owner.pos,1)
local count=m.give(owner,id,n)
print('AP_GIVE:'..count..':'..n)
