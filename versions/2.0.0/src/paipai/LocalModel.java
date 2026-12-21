package paipai;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** No HTTP listener. Prompts are private to the local CLI, which runs once per request. */
final class LocalModel {
    private static final Path dir=Path.of(System.getenv().getOrDefault("LOCALAPPDATA",System.getProperty("user.home")),"CarpetCompanion","offline-qwen");
    private static final AtomicReference<Process> proc=new AtomicReference<>();
    static boolean ready(){return Files.isRegularFile(dir.resolve("llama-completion.exe"))&&Files.isRegularFile(dir.resolve("qwen.gguf"));}
    static void cancel(){var p=proc.getAndSet(null);if(p!=null)p.destroyForcibly();}
    static String plan(String text)throws InterruptedException{
        String prompt="你负责把Minecraft中文任务转成脚本。只输出英文动作+物品ID+阿拉伯数字，禁止解释，多个步骤用分号隔开。物品ID不要带minecraft:。需要成品交货使用order，单纯合成craft，挖矿mine，种植plant，收割harvest，取出withdraw，存入deposit，烧制smelt，整理箱子sort，移动go X Y Z。不能处理就输出NONE。例子：弄些木棍给我 -> order stick 4；我需要两把铁斧 -> order iron_axe 2；先挖两个铁矿，再存入箱子 -> mine iron_ore 2;deposit raw_iron 2；做两座传送木碑 -> order waystones:waystone 2。";
        String generated=run(prompt,text,92);
        if(generated.isEmpty())return "";
        var plan=Planner.read(generated,true);
        if(plan.isEmpty())return "";
        for(var s:plan)if(Planner.ITEMS.contains(s.op())&&Storage.filter(s.item())==null)return "";
        return Planner.show(plan);
    }
    static String chat(String text)throws InterruptedException{
        return run("你是我的世界单人游戏里的假人MC_GPT。请用简短自然的中文回答，不能假装已经操作，不确定请说不知道。",text,160);
    }
    private static String run(String sys,String text,int tokens)throws InterruptedException{
        if(!ready()||Thread.currentThread().isInterrupted())return "";
        Process p=null;Path input=null,output=null;
        try{
            input=Files.createTempFile(dir,"ask-",".txt");output=Files.createTempFile(dir,"reply-",".txt");
            Files.writeString(input,"<|im_start|>system\n"+sys+"<|im_end|>\n<|im_start|>user\n"+text.replace("<|","").replace("|>","")+"<|im_end|>\n<|im_start|>assistant\n");
            var pb=new ProcessBuilder(dir.resolve("llama-completion.exe").toString(),"-m","qwen.gguf","-f",input.getFileName().toString(),"--offline","--no-conversation","--no-display-prompt","--no-warmup","--no-perf","--log-verbosity","0","--no-escape","-c","2048","-t","4","--temp","0","-n",Integer.toString(tokens));
            pb.directory(dir.toFile());pb.redirectOutput(output.toFile());pb.redirectError(ProcessBuilder.Redirect.DISCARD);
            p=pb.start();proc.set(p);p.getOutputStream().close();
            if(!p.waitFor(50,TimeUnit.SECONDS)||p.exitValue()!=0||Files.size(output)>24000)return "";
            return Files.readString(output).split("<\\|im_end\\|>|\\[end of text\\]",2)[0].strip().replaceAll("[\\p{Cc}\\p{Cf}§]+"," ").strip();
        }catch(java.io.IOException e){return "";}
        finally{
            if(p!=null){proc.compareAndSet(p,null);if(p.isAlive())p.destroyForcibly();}
            try{if(input!=null)Files.deleteIfExists(input);if(output!=null)Files.deleteIfExists(output);}catch(Exception ignored){}
        }
    }
}

