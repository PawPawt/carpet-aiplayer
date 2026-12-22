package paipai;

import java.nio.file.Files;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;

/** A live observation produces one bounded tool decision. Only numeric state can enter Lua. */
final class ForestDecision {
    enum Action {
        SEARCH("再搜捡一次"), WAIT("等树叶掉落再捡"), FINISH("按实收补种并推进任务");
        final String label;
        Action(String label){this.label=label;}
    }
    record Observation(int start,int expected,int held,int visible,int failures,int above) {}
    record Decision(Observation seen,Action action,boolean inferred){
        String lua(){
            return "{start="+seen.start+",expected="+seen.expected+",choice='"+action.name()+"'}";
        }
        String label(){
            return (inferred?"本地模型决策":"模型不可用，按原任务收尾")+" · "+action.label+
                "（已捡 "+seen.held+"，可见 "+seen.visible+"，寻路失败 "+seen.failures+"）";
        }
    }
    private static final String SYSTEM="""
        你是树场的现场调度者。第一遍拾取结束了，树已经砍下。根据玩家偏好、当前可见物品、实际拾取和寻路反馈决定下一步。
        只输出一个动作名。SEARCH 表示立即向可见的掉落物再寻路拾取一次。
        WAIT 表示等树叶衰减几秒再寻路拾取一次，适合仍有掉落物卡在高处时。
        FINISH 表示按实际所得存放并补种，依原任务推进。看不见的原木可能已经掉出平台，不能算作收获。
        三个动作最终都遵守原本的存放方式和停止条件。不能编造物品、数量或路径。不要输出解释或代码。
        """;
    private static String preference(){
        var p=FabricLoader.getInstance().getConfigDir().resolve("carpet-aiplayer/forest-preference.txt");
        try{
            if(Files.isRegularFile(p)&&Files.size(p)<4096){
                String text=Files.readString(p).strip();
                if(!text.isEmpty())return text.substring(0,Math.min(text.length(),300));
            }
        }catch(java.io.IOException ignored){}
        return "按当前任务目标权衡捡齐和工作效率。";
    }
    static Decision choose(ForestPlan.State farm,Observation o)throws InterruptedException{
        String input="原任务："+farm.order+"\n玩家偏好："+preference()+
            "\n已完成轮数="+farm.done+"，入箱="+farm.store+"，已确认总数="+farm.total+
            "，库存目标="+farm.limit+"，本轮观察到="+o.expected+"，已经捡到="+o.held+
            "，仍可见的原木数量="+o.visible+"，其中高处="+o.above+"，寻路报错次数="+o.failures;
        if(LocalModel.ready()){
            try{
                String value=LocalModel.run(SYSTEM,input,18).strip().toUpperCase(Locale.ROOT).replaceAll("[。.!！]$","");
                return new Decision(o,Action.valueOf(value),true);
            }catch(IllegalStateException|IllegalArgumentException unavailable){
                // Do not report a model choice when inference failed or produced an unknown operation.
            }
        }
        return new Decision(o,Action.FINISH,false);
    }
}
