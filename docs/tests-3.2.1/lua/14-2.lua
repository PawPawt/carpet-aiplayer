local m=minecraft
-- recipe plan
do local id='minecraft:coal' local goal=1
for attempt=1,3 do if m.count(id)>=goal then break end for _,e in ipairs(m.entities('item',{radius=20})) do if e.item==id and m.count(id)<goal then pcall(m.walk,e) m.wait(0.45) end end end
assert(m.count(id)>=goal,'missing pickup '..id) end
m.take({x=-53,y=116,z=73},'minecraft:oak_log',3)
m.take({x=-53,y=116,z=73},'minecraft:cobblestone',3)
m.make('minecraft:oak_planks',4)
m.make('minecraft:stick',4)
m.make('minecraft:stone_pickaxe',1)
m.make('minecraft:oak_planks',8)
m.make('minecraft:chest',1)
m.make('minecraft:torch',4)
assert(m.count('minecraft:stone_pickaxe')>=1,'missing minecraft:stone_pickaxe')
assert(m.count('minecraft:chest')>=1,'missing minecraft:chest')
assert(m.count('minecraft:torch')>=4,'missing minecraft:torch')
local owner=m.owner()
assert(owner.online,'offline')
m.walk(owner.pos,1)
assert(m.give(m.owner(),'minecraft:stone_pickaxe',1)==1,'delivery incomplete')
assert(m.give(m.owner(),'minecraft:chest',1)==1,'delivery incomplete')
assert(m.give(m.owner(),'minecraft:torch',4)==4,'delivery incomplete')
print('DELIVERY_DONE')
