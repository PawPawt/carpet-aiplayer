package paipai;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.AudioFormat;

/** Offline desktop speech engine. Run on a worker thread, once per recording. */
final class VoiceBackend {
    private VoiceBackend() {}
    private static final Path EXE = Path.of(System.getenv().getOrDefault("SystemRoot", "C:\\Windows"),
            "System32", "WindowsPowerShell", "v1.0", "powershell.exe");

    static boolean available() {
        if(AudioBridge.local())return AudioBridge.installed();
        return System.getProperty("os.name","").toLowerCase(Locale.ROOT).startsWith("windows")
                && Files.isRegularFile(EXE);
    }

    // Only this constant is an argument to PowerShell. Neither the filename nor recognized text is code.
    // The grammar handles short game commands. Use general dictation if there is no complete, confident match.
    private static final String SCRIPT = """
        $ErrorActionPreference='Stop'
        $ProgressPreference='SilentlyContinue'
        $engine=$null
        try {
          Add-Type -AssemblyName System.Speech
          $info=[System.Speech.Recognition.SpeechRecognitionEngine]::InstalledRecognizers() | Where-Object { $_.Culture.Name -eq 'zh-CN' } | Select-Object -First 1
          if($null -eq $info){ [Console]::WriteLine('NO_ENGINE'); exit 0 }
          $engine=[System.Speech.Recognition.SpeechRecognitionEngine]::new($info)
          $file=$env:CARPET_AI_VOICE_WAV
          function Add-VoiceRule([string[]]$parts) {
            $builder=[System.Speech.Recognition.GrammarBuilder]::new()
            $builder.Culture=$info.Culture
            foreach($part in $parts) {
              $choices=[System.Speech.Recognition.Choices]::new()
              $choices.Add([string[]]$part.Split(' '))
              $builder.Append($choices)
            }
            $engine.LoadGrammar([System.Speech.Recognition.Grammar]::new($builder))
          }
          Add-VoiceRule @('确认执行 确定执行 取消执行 取消确认 结束对话 关闭语音 退出语音 你好 你是谁 今天天气真好 召唤假人 召唤助手 召唤伙伴 跟我 跟我走 跟着我 跟随我 跟上我 过来 回来 过来一下 来我身边 到我身边 到我这边来 回到我身边 靠近我 走过来 到我这里来 走一下 走走 往前走一下 跳一下 跳跃 停 停止 停下来 别动 不要动 停止任务 取消任务 停止跟随 潜行 蹲下 起来 站起来 看着我 左转 右转 转身 交换副手 交换主副手 查看背包 打开背包 你在哪里 你在干什么 你会做什么 你能做什么 帮我看一下背包 整理箱子 帮我整理箱子 整理仓库 砍树 去砍树 帮我砍树 等树长大 帮我收庄稼 自动收庄稼 收庄稼 收割庄稼 收割农作物 帮我收割庄稼 帮我自动收庄稼 帮我收割农作物 种田 养牛 剪羊毛 挤牛奶 钓鱼 去钓鱼 去挖矿 去睡觉')
          Add-VoiceRule @('前进 后退 走 往前走 向前走 向后走 向左走 向右走 左移 右移 疾跑','一 二 两 三 四 五 六 七 八 九 十 十一 十二','步 格 米')
          $items='木头 木材 橡木 原木 橡木原木 金合欢原木 木板 木棍 工作台 熔炉 箱子 火把 煤炭 木炭 石头 圆石 石砖 泥土 砂砾 沙子 玻璃 铁矿 铁矿石 铁锭 金锭 钻石 铁斧 铁镐 铁剑 铁锹 石斧 石镐 木斧 木镐 钻石镐 钻石剑 末影珍珠 传送木碑 传送核心 面包 小麦 小麦种子 胡萝卜 马铃薯 土豆 甜菜根 甘蔗 竹子 西瓜 南瓜 地狱疣 骨粉 羊毛 牛奶 水桶 苹果 牛 羊 猪 鸡'
          $acts='我想要 我需要 我缺 我还缺 我还差 我要 给我 帮我做 帮我合成 帮我制作 帮我拿 帮我收集 帮我挖 帮我收割 帮我种 帮我种植 做 合成 制作 拿 拿来 收集 挖 挖掘 开采 种 种植 补种 收割 收获 收割补种 烧制 取出 存入 放置 喂养 繁殖'
          Add-VoiceRule @($acts,$items)
          $nums='一 二 两 三 四 五 六 七 八 九 十 十六 二十 三十二 六十四'
          Add-VoiceRule @($acts,$nums,'个 组',$items)
          Add-VoiceRule @($acts,$nums,'把','铁斧 铁镐 铁剑 铁锹 石斧 石镐 木斧 木镐 钻石镐 钻石剑')
          Add-VoiceRule @($acts,$nums,'块','石头 圆石 石砖 泥土 玻璃 木板 原木 煤炭 铁锭 金锭 面包 西瓜')
          Add-VoiceRule @($acts,$nums,'只','牛 羊 猪 鸡')
          Add-VoiceRule @($acts,$nums,'根','木棍 甘蔗 竹子 原木 胡萝卜 火把')
          Add-VoiceRule @($acts,$nums,'座','传送木碑')
          Add-VoiceRule @($acts,$nums,'颗','末影珍珠 钻石 小麦种子')
          $engine.SetInputToWaveFile($file)
          $hit=$engine.Recognize([TimeSpan]::FromSeconds(12))
          $out=''
          if($null -ne $hit -and $hit.Confidence -ge 0.72){
            $endMS=$hit.Audio.AudioPosition.TotalMilliseconds + $hit.Audio.Duration.TotalMilliseconds
            $startMS=[int]$env:CARPET_AI_VOICE_FIRST
            $lengthMS=[int]$env:CARPET_AI_VOICE_LAST
            if($hit.Audio.AudioPosition.TotalMilliseconds - $startMS -le 420 -and $lengthMS - $endMS -le 420){ $out=$hit.Text }
          }
          if(!$out) {
            $engine.SetInputToNull()
            $engine.UnloadAllGrammars()
            $engine.LoadGrammar([System.Speech.Recognition.DictationGrammar]::new())
            $engine.SetInputToWaveFile($file)
            for($i=0; $i -lt 12; $i++) {
              $next=$engine.Recognize([TimeSpan]::FromSeconds(12))
              if($null -eq $next){ break }
              $out += $next.Text
              if($engine.AudioState -eq [System.Speech.Recognition.AudioState]::Stopped){ break }
            }
          }
          [Console]::WriteLine('TEXT:'+ [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($out)))
        } catch { [Console]::WriteLine('ENGINE_FAILURE') }
        finally { if($null -ne $engine){ $engine.Dispose() } }
        """;

    // Measure audible boundaries, so that waiting before speaking or releasing the key late
    // does not turn a short command into free dictation, nor accept just part of a sentence.
    private static int[] speechBounds(Path wav) throws Exception {
        try(var in=AudioSystem.getAudioInputStream(wav.toFile())) {
            AudioFormat format=in.getFormat();
            if(format.getChannels()!=1||format.getSampleRate()!=16000f||format.getSampleSizeInBits()!=16||
                    format.isBigEndian()||!AudioFormat.Encoding.PCM_SIGNED.equals(format.getEncoding()))
                throw new IOException("录音格式需要 16 kHz 单声道 16 位 PCM。");
            byte[] audio=in.readNBytes(3_200_000);
            long[] energies=new long[(audio.length+639)/640];
            long max=0;
            for(int n=0;n+1<audio.length;n+=2){
                int value=(audio[n]&255)|(audio[n+1]<<8);
                long energy=(energies[n/640]+=(long)value*value);
                max=Math.max(max,energy);
            }
            long threshold=Math.max(320L*24*24,max/256);
            int first=0,last=energies.length;
            while(first<last&&energies[first]<threshold)first++;
            while(last>first&&energies[last-1]<threshold)last--;
            return new int[]{first*20,last*20};
        }
    }

    static String recognize(Path wav) throws Exception {
        if(!available()) throw new IOException("此电脑无法使用 Windows 本地中文语音识别。");
        if(!Files.isRegularFile(wav) || Files.size(wav)<44 || Files.size(wav)>3_200_000)
            throw new IOException("录音无效或过长，请重新录制。");
        if(AudioBridge.local())try(var stream=AudioSystem.getAudioInputStream(wav.toFile())){
            if(!stream.getFormat().matches(new AudioFormat(16000f,16,1,true,false)))throw new IOException("需要 16kHz 单声道录音");
            return AudioBridge.recognize(stream.readAllBytes());
        }
        int[] bounds=speechBounds(wav);
        if(bounds[1]-bounds[0]<100)return "";
        var builder=new ProcessBuilder(EXE.toString(),"-NoLogo","-NoProfile","-NonInteractive","-WindowStyle","Hidden","-Command",SCRIPT);
        builder.environment().put("CARPET_AI_VOICE_WAV",wav.toAbsolutePath().normalize().toString());
        builder.environment().put("CARPET_AI_VOICE_FIRST",Integer.toString(bounds[0]));
        builder.environment().put("CARPET_AI_VOICE_LAST",Integer.toString(bounds[1]));
        builder.redirectError(ProcessBuilder.Redirect.DISCARD);
        var process=builder.start();
        try {
            process.getOutputStream().close();
            if(!process.waitFor(25,TimeUnit.SECONDS))throw new IOException("本地语音识别超时，请重试。");
            String line=new String(process.getInputStream().readNBytes(4096),StandardCharsets.US_ASCII).strip();
            if(line.equals("NO_ENGINE")) throw new IOException("请在 Windows 语言设置中安装中文（简体，中国）的语音识别组件。");
            if(process.exitValue()!=0 || !line.startsWith("TEXT:"))throw new IOException("Windows 本地中文语音识别失败，请检查语音组件。");
            String text=new String(Base64.getDecoder().decode(line.substring(5)),StandardCharsets.UTF_8);
            return text.replaceAll("[\\p{Cc}\\p{Cf}§]+","").strip()
                    .replaceAll("(?<=[\\p{IsHan}0-9]) +(?=[\\p{IsHan}0-9])","");
        } finally {
            if(process.isAlive())process.destroyForcibly();
            process.getInputStream().close();
        }
    }
}



