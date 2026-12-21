package paipai;

import carpet.fakes.ServerPlayerInterface;
import net.minecraft.*;
import java.util.*;

final class LocalActions {
    static void doAction(class_310 mc,String id){
        var server=mc.method_1576();
        UUID owner=mc.field_1724.method_5667();
        if(server==null)return;
        server.execute(()->{
            var p=server.method_3760().method_14602(owner);
            if(p==null||!server.method_19466(p.method_7334()))return;
            var bot=server.method_3760().method_14566(Body.NAME);
            if(!Body.mine(bot,owner)){Body.say(server,"请先使用 /ai spawn 召唤专属假人。");return;}
            var pack=((ServerPlayerInterface)bot).getActionPack();
            if(id.equals("BOTPOS")){
                var pos=bot.method_24515();
                Body.say(server,"我在 "+bot.method_51469().method_27983().method_29177()+"，坐标 "+pos.method_10263()+" "+pos.method_10264()+" "+pos.method_10260()
                    +(p.method_51469()==bot.method_51469()?"，离你约 "+Math.round(p.method_5739(bot))+" 格。":"，和你不在同一维度。"));return;
            }
            if(id.equals("BOTHEALTH")){
                Body.say(server,"我还有 "+bot.method_6032()+"/"+bot.method_6063()+" 点生命，饥饿值 "+bot.method_7344().method_7586()+"/20。");return;
            }
            if(id.equals("BOTITEM")){
                int slots=0,logs=0;var items=new LinkedHashMap<String,Integer>();
                for(var i:bot.method_31548().field_7547) {
                    if(i.method_7960()){slots++;continue;}
                    if(i.method_31573(class_3489.field_15539))logs+=i.method_7947();
                    items.merge(i.method_7909().method_7848().getString(),i.method_7947(),Integer::sum);
                }
                var list=new StringJoiner("、");items.entrySet().stream().limit(5).forEach(e->list.add(e.getKey()+"×"+e.getValue()));
                String hand=bot.method_6047().method_7960()?"空手":bot.method_6047().method_7909().method_7848().getString();
                Body.say(server,"我主手是"+hand+"，背包有 "+slots+" 个空位、"+logs+" 个原木。"+list);return;
            }
            if(TreeJob.busy(server)||Controls.busy(server)||Jobs.busy(server)){Body.say(server,"动作进行中，请先用 /ai stop 安全停止。");return;}
            if(bot.method_51469()!=p.method_51469()||!bot.method_5805()){Body.say(server,"请让假人在你所在的维度上线。");return;}
            String reply=switch(id){
                case "LOOK" -> {pack.lookAt(p.method_33571());yield "我在看你。";}
                case "SNEAK" -> {pack.setSneaking(true);yield "已蹲下。";}
                case "STAND" -> {pack.setSneaking(false);yield "已站起。";}
                case "LEFT" -> {pack.turn(-90f,0f);yield "已向左转。";}
                case "RIGHT" -> {pack.turn(90f,0f);yield "已向右转。";}
                case "BACK" -> {pack.turn(180f,0f);yield "已转身。";}
                case "UP" -> {pack.look(class_2350.field_11036);yield "已抬头。";}
                case "DOWN" -> {pack.look(class_2350.field_11033);yield "已低头。";}
                case "EAST" -> {pack.look(class_2350.field_11034);yield "已朝东。";}
                case "WEST" -> {pack.look(class_2350.field_11039);yield "已朝西。";}
                case "SOUTH" -> {pack.look(class_2350.field_11035);yield "已朝南。";}
                case "NORTH" -> {pack.look(class_2350.field_11043);yield "已朝北。";}
                default -> {
                    if(id.matches("SLOT[1-9]")){
                        int slot=id.charAt(4)-'0';
                        pack.setSlot(slot);yield "已切到第 "+slot+" 格。";
                    }
                    yield "暂时不会这个动作。";
                }
            };
            Body.say(server,reply);
        });
    }
}

