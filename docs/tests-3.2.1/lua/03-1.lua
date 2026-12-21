-- aiplayer/order-v1
local p={x=-50,y=116,z=71}
minecraft.walk(p,1)
local a=minecraft.self().pos
if math.abs(a.x-p.x)<=1.6 and math.abs(a.y-p.y)<=1 and math.abs(a.z-p.z)<=1.6 then print('AP_ARRIVE') else print('AP_BLOCKED') end
