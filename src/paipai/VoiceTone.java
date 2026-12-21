package paipai;

import java.util.Locale;
import java.util.List;
import java.util.ArrayList;
import java.util.regex.Pattern;

final class VoiceTone {
    private VoiceTone(){}
    static final String[] LABELS={"女声一","女声二","男声一","男声二","系统原声","Serena"};
    static final int[] IDS={10,28,58,70,-1,-2};
    static final int[] RATES={90,100,110,120};
    static volatile int choice=0;
    static volatile int rate=110;
    static boolean serena(){return choice==5;}
    static boolean neural(){return IDS[choice]>=0;}
    static String label(){return LABELS[choice];}
    static String speed(){if(serena())return "原速";return String.format(Locale.ROOT,"%.1f ×",rate/100.0);}
    static String forSpeech(String s){
        String raw=s.replaceAll("§[0-9A-FK-ORa-fk-or]","").replaceAll("[\\p{Cc}\\p{Cf}]+"," ").strip();
        if(raw.contains("请先用 /ai spawn"))return "先把我叫出来吧。你可以直接说，召唤假人。";
        if(raw.startsWith("MC_GPT 已上线"))return "我来啦！要我跟着你，还是去干点活？";
        if(raw.startsWith("我是 MC_GPT，你的空岛伙伴"))return "我是你的空岛伙伴呀。想聊什么，直接跟我说就好。";
        if(raw.startsWith("收到「")&&raw.contains("确认执行"))raw=raw.replace("收到「","好，").replace("」。请说","。要开始的话，就说");
        return raw.replaceAll("(?i)MC[ _]GPT","MC GPT").replaceAll("(?i)(?:@|＠)AI","助手")
                .replace("/ai confirm","确认执行").replace("/ai stop","停止任务")
                .replace("/ai spawn","召唤假人").replace("/player MC GPT spawn","召唤假人")
                .replaceAll("(?i)https?://\\S+","链接")
                .replaceAll("[\\x60#*_~]"," ").replaceAll("[·|：:]","，")
                .replaceAll("[（(「」“”【】）)]","").replaceAll("[，。]+([。！？])","$1")
                .replaceAll("，+","，").replaceAll("\\s+"," ").strip();
    }
    static List<String> segments(String text){
        var out=new ArrayList<String>();int begin=0;int lastPause=-1;
        for(int i=0;i<text.length();i++){
            char c=text.charAt(i);int size=i-begin+1;
            if("，、,；;".indexOf(c)>=0)lastPause=i;
            if(Character.isHighSurrogate(c))continue;
            boolean strong="。？！!?".indexOf(c)>=0;
            int cap=out.isEmpty()?22:38;
            if((strong&&size>=5)||size>=cap||out.isEmpty()&&size>=8&&lastPause==i&&i+5<text.length()){
                int cut=size>=cap&&!strong&&lastPause>=begin+5?lastPause+1:i+1;
                var piece=text.substring(begin,cut).strip();
                if(piece.matches("(?s).*[\\p{L}\\p{N}].*"))out.add(piece);
                begin=cut;lastPause=-1;
            }
        }
        String tail=text.substring(begin).strip();
        if(tail.matches("(?s).*[\\p{L}\\p{N}].*")){
            if(tail.length()<5&&!out.isEmpty())out.set(out.size()-1,out.get(out.size()-1)+tail);
            else out.add(tail);
        }
        return out;
    }
}
