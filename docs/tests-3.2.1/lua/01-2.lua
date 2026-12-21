local m=minecraft
-- recipe plan
do local id='minecraft:coal' local goal=1
for attempt=1,3 do if m.count(id)>=goal then break end for _,e in ipairs(m.entities('item',{radius=20})) do if e.item==id and m.count(id)<goal then pcall(m.walk,e) m.wait(0.45) end end end
assert(m.count(id)>=goal,'missing pickup '..id) end
m.make('minecraft:torch',4)
assert(m.count('minecraft:torch')>=4,'missing minecraft:torch')
local owner=m.owner()
assert(owner.online,'offline')
m.walk(owner.pos,1)
assert(m.give(m.owner(),'minecraft:torch',4)==4,'delivery incomplete')
print('DELIVERY_DONE')
