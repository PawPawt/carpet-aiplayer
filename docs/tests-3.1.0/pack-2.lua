local m=minecraft
-- recipe plan
do local id='minecraft:coal' local before=m.count(id) local got=false
for _,e in ipairs(m.entities('item',{radius=20})) do if e.item==id then m.walk(e) m.wait(0.25) if m.count(id)>before then got=true break end end end
assert(got,'missing pickup '..id) end
m.take({x=-34,y=114,z=59},'minecraft:oak_log',4)
m.take({x=-50,y=114,z=59},'minecraft:cobblestone',3)
m.make('minecraft:oak_planks',4)
m.make('minecraft:crafting_table',1)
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
