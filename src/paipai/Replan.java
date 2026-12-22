package paipai;

import java.util.*;

/** The model can change the method or defer independent work, never invent another delivery. */
final class Replan {
    enum Move { WIDER, WAIT, LATER, RETRY, REPORT }
    private static final String GUIDE="""
        你要替游戏玩家处理任务失败，选择一个可执行的替代方案。只返回一个可用的英文代号。
        WIDER 扩大搜索范围，检查更远的容器、作物或地上物品。缺货且原先仅检查附近时优先考虑。
        WAIT 等一会再检查，适用于尚未成熟或物品可能稍后出现。
        LATER 先完成另一项互相独立的任务，再回来重试当前步骤。
        RETRY 从当前位置重新寻路并重试。REPORT 没有可行方案时如实报告未完成部分。
        不重复已完成步骤，不改变目标或数量。如果之前的方案没有进展，选别的方案。不要解释。
        """;
    static Move choose(String task,String current,String result,List<String> remaining,EnumSet<Move> choices)throws InterruptedException{
        if(!LocalModel.ready())return Move.REPORT;
        try{
            String observation="原任务："+task.substring(0,Math.min(task.length(),480))+"\n当前目标："+current+
                "\n实际反馈："+result+"\n后续目标："+remaining+"\n可选动作："+choices;
            for(int i=0;i<2;i++){
                String raw=LocalModel.run(GUIDE,observation,20).trim().toUpperCase(Locale.ROOT).replaceAll("[。.!！]$","");
                for(var move:choices)if(move.name().equals(raw))return move;
                observation+="\n上次输出无效，只能选择 "+choices;
            }
        }catch(IllegalStateException ignored){}
        return Move.REPORT;
    }
}
