package paipai;

import paipai.Planner.Step;
import net.minecraft.*;
import java.util.*;
import carpet.helpers.EntityPlayerActionPack.*;

final class Misc {
    final Toolkit t;
    final Navigator nav;
    final class_3222 b;
    final Step st;
    int age,active,attempts,initial;
    String message="";
    class_2338 dest,expected;
    boolean jumping,using;
    final boolean sneaked;
    Misc(Toolkit t,Navigator nav,Step step){this.t=t;this.nav=nav;b=t.bot;st=step;sneaked=b.method_5715();}
    void stop(){if(jumping)t.pack.start(ActionType.JUMP,null);if(using&&b.method_6115())b.method_6075();t.pack.stopMovement().setSneaking(sneaked);}
    int fail(String reason){message=reason;return -1;}
    int ok(String reason){message=reason;return 1;}
    int near(double radius){
        if(dest==null)return fail("附近没有找到可用目标。");
        int r=nav.tick(dest,radius);if(r<0)return fail(nav.reason());if(r==1)nav.stop();return r;
    }
    class_2338 ground(){
        for(var p:class_2338.method_25996(b.method_24515().method_10074(),3,0,3)){
            var above=p.method_10084();
            if(!t.world.method_22340(p)||t.d(above)<1||!t.world.method_8320(above).method_26215()||
               !t.world.method_8320(p).method_26206(t.world,p,class_2350.field_11036)||t.world.method_8320(p).method_31709())continue;
            if(t.world.method_8335(b,new class_238(above)).isEmpty())return p.method_10062();
        }
        return null;
    }
    int tick(){
        age++;String op=st.op(),item=st.item();
        switch(op){
            case "wear" -> {int k=t.armor();return ok("已换上 "+k+" 件更好的护甲。");}
            case "equip" -> {return t.select(item)?ok("已拿起 "+Toolkit.label(item)+"。"):fail("背包没有 "+Toolkit.label(item)+"。");}
            case "eat","shield","drink","use" -> {
                if(age==1){
                    if(op.equals("drink"))item="potion";if(op.equals("shield"))item="shield";
                    if(!t.select(item))return fail("缺少 "+Toolkit.label(item)+"。");
                    if(op.equals("eat")&&!b.method_6047().method_19267())return fail("这不是可食用物品。");
                    initial=t.count(item);using=true;
                    if(!t.air()&&!b.method_6115())return fail("当前无法使用手里的物品。");
                    if(!b.method_6115())return 1;return 0;
                }
                if(op.equals("shield"))return age>100?1:b.method_6115()?0:fail("举盾已中断。");
                if(age>150)return fail("物品使用超时。");
                if(b.method_6115())return 0;
                return !op.equals("use")&&t.count(op.equals("drink")?"potion":item)>=initial?fail("未消耗对应物品。"):1;
            }
            case "pickup" -> {
                if(age>450)return fail("附近仍有没捡到的掉落物。");
                var entities=t.world.method_8390(class_1542.class,b.method_5829().method_1014(7),e->e.method_5805());
                var nearest=entities.stream().min(Comparator.comparingDouble(b::method_5858)).orElse(null);
                if(nearest==null)return age<12?0:1;
                dest=nearest.method_24515();int r=near(.8);return r<0?r:0;
            }
            case "torch","irrigate","place","bench","furnace" -> {
                if(op.equals("irrigate")&&t.world.method_27983().equals(class_1937.field_25180))return fail("下界不能布置普通水源。");
                String type=switch(op){case "bench"->"crafting_table";case "furnace"->"furnace";case "torch"->"torch";case "irrigate"->"water_bucket";default->item;};
                if(!t.select(type))return fail("缺少 "+Toolkit.label(type)+"。");
                if(!op.equals("irrigate")&&!(b.method_6047().method_7909() instanceof class_1747))return fail("手中的物品不能作为建材放置。");
                if(type.matches(".*(?:tnt|respawn_anchor|end_crystal|lava).*"))return fail("不自动放置高风险方块。");
                if(dest==null)dest=(op.equals("bench")||op.equals("furnace")||t.focus==null)?ground():t.focus;
                int r=near(3.25);if(r<=0)return r;
                var above=dest.method_10084();
                if(!t.world.method_8320(above).method_26215()||t.world.method_8320(dest).method_31709())return fail("请指向上方有空位的普通地面。");
                if(op.equals("irrigate")){
                    t.pack.lookAt(class_243.method_24953(dest).method_1031(0,.49,0));
                    if(!t.air()||!t.at(above).equals("water"))return fail("没有成功放下水源。");
                }else if(!t.click(dest,class_2350.field_11036)||t.world.method_8320(above).method_26215())return fail("放置失败，可能被遮挡。");
                return ok("已放置 "+Toolkit.label(type)+"。");
            }
            case "sleep" -> {
                if(dest==null)dest=t.find(x->x.endsWith("_bed"));
                int r=near(2.3);if(r<=0)return r;
                if(!t.world.method_27983().equals(class_1937.field_25179))return fail("只在主世界尝试睡觉。");
                if(b.method_7269(dest).right().isPresent()&&b.method_6113())return ok("已经躺下。");
                return fail("现在不能睡觉，请检查时间、床位和周围怪物。");
            }
            case "escape" -> {
                if(dest==null){
                    for(var p:class_2338.method_25996(b.method_24515(),5,2,5)){
                        if(t.d(p)<4||!t.world.method_22340(p)||!t.world.method_8320(p).method_26215()||!t.world.method_8320(p.method_10084()).method_26215())continue;
                        var under=p.method_10074();
                        if(t.world.method_8320(under).method_26206(t.world,under,class_2350.field_11036)&&!t.at(under).matches(".*(?:magma|fire|cactus).*")){dest=p.method_10062();break;}
                    }
                }
                return near(0);
            }
            case "glide" -> {return b.method_23668()?1:fail("需要穿上可用鞘翅并在空中展开。");}
            case "swim","dive" -> {
                if(!b.method_5799())return fail("需要先进入水中。");
                if(op.equals("swim")){
                    if(!b.method_5869())return 1;
                    if(!jumping){t.pack.start(ActionType.JUMP,Action.continuous());jumping=true;}
                }else t.pack.setSneaking(true);
                return age>=40?1:0;
            }
            case "portal" -> {
                if(dest==null)dest=t.find("nether_portal"::equals);
                if(b.method_30230()){
                    if(age>450)return fail("仍处于传送冷却，请先离开传送门。");
                    if(t.at(b.method_24515()).equals("nether_portal"))return fail("假人在门内且有传送冷却，请先走出门框。");
                    return 0;
                }
                if(active==0){int r=near(1.35);if(r<=0)return r;active=age;}
                if(age-active>180)return fail("进门超时，未确认跨维度。");
                if(t.at(b.method_24515()).equals("nether_portal"))t.pack.stopMovement();
                else t.pack.lookAt(class_243.method_24953(dest)).setForward(.4f);return 0;
            }
            case "waystone" -> {return warp(item);}
            default -> {return fail("动作未注册。");}
        }
    }
    private int warp(String name){
        if(expected!=null){
            if(t.d(expected)<36)return ok("已抵达木碑 "+name+"。");
            return age-active>120?fail("传送未确认，请检查经验、冷却和木碑权限。"):0;
        }
        if(dest==null)dest=t.find("waystones:waystone"::equals);
        int r=near(2.8);if(r<=0)return r;
        try{
            String root="net.blay09.mods.waystones.";
            var menu=Class.forName(root+"menu.WaystoneSelectionMenu");var api=Class.forName(root+"api.Waystone");
            if(!menu.isInstance(b.field_7512)){
                t.pack.setSneaking(false);t.click(dest,class_2350.field_11036);
                if(!menu.isInstance(b.field_7512))return ++attempts<3?0:fail("木碑没有打开，请先命名并激活。");
            }
            Object chosen=null;
            for(Object w:(Collection<?>)menu.getMethod("getWaystones").invoke(b.field_7512)){
                if(!((class_2561)api.getMethod("getName").invoke(w)).getString().equalsIgnoreCase(name))continue;
                if(chosen!=null){b.method_7346();return fail("同名木碑不止一个。");}chosen=w;
            }
            if(chosen==null){b.method_7346();return fail("假人可用的木碑列表中没有 "+name+"。");}
            var msg=Class.forName(root+"network.message.SelectWaystoneMessage");
            expected=(class_2338)api.getMethod("getPos").invoke(chosen);
            var req=msg.getConstructor(UUID.class).newInstance(api.getMethod("getWaystoneUid").invoke(chosen));
            msg.getMethod("handle",class_3222.class,msg).invoke(null,b,req);active=age;return 0;
        }catch(ReflectiveOperationException|LinkageError e){b.method_7346();return fail("当前木碑接口不匹配，未确认传送。");}
    }
}
