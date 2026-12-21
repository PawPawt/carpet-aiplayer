local m=minecraft
-- recipe plan
do local id='minecraft:cobblestone' local goal=1
for attempt=1,3 do if m.count(id)>=goal then break end for _,e in ipairs(m.entities('item',{radius=20})) do if e.item==id and m.count(id)<goal then pcall(m.walk,e) m.wait(0.45) end end end
assert(m.count(id)>=goal,'missing pickup '..id) end
do local id='minecraft:cobblestone' local goal=2
for attempt=1,3 do if m.count(id)>=goal then break end for _,e in ipairs(m.entities('item',{radius=20})) do if e.item==id and m.count(id)<goal then pcall(m.walk,e) m.wait(0.45) end end end
assert(m.count(id)>=goal,'missing pickup '..id) end
do local id='minecraft:cobblestone' local goal=3
for attempt=1,3 do if m.count(id)>=goal then break end for _,e in ipairs(m.entities('item',{radius=20})) do if e.item==id and m.count(id)<goal then pcall(m.walk,e) m.wait(0.45) end end end
assert(m.count(id)>=goal,'missing pickup '..id) end
m.take({x=-53,y=116,z=73},'minecraft:stick',2)
m.make('minecraft:stone_pickaxe',1)
assert(m.count('minecraft:stone_pickaxe')>=1,'missing minecraft:stone_pickaxe')
local owner=m.owner()
assert(owner.online,'offline')
m.walk(owner.pos,1)
assert(m.give(m.owner(),'minecraft:stone_pickaxe',1)==1,'delivery incomplete')
print('DELIVERY_DONE')
