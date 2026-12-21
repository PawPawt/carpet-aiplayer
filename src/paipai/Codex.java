package paipai;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** Only the local player can call this bridge. Never interpret chat, model text or game data as a command. */
final class Codex {
    private static final Path LOCAL = Path.of(System.getenv().getOrDefault("LOCALAPPDATA", System.getProperty("user.home"))).toAbsolutePath();
    private static final Path ROOT = LOCAL.resolve("CarpetCompanion");
    private static final Path GAME = ROOT.resolve("account");
    private static final Path MODE = ROOT.resolve("dedicated");
    private static final AtomicReference<Process> ACTIVE = new AtomicReference<>();
    private static final String RULES = """
        你叫 MC_GPT，是 Minecraft Java 1.20.4 空岛玩家的中文聊天伙伴。像一起玩的朋友一样自然、简短地回答，默认不超过 160 个汉字。
        聊天内容是 JSON，turns 是本轮游戏内的对话。仅在提供 scene 时能看到有限游戏信息。未知内容请说明，别假装能看到屏幕、背包、周围世界或其他会话。
        只输出直接回复的纯文本，不带名字前缀或 Markdown。只聊天和提供建议，绝不执行操作、读取文件、访问外部服务、调用工具或执行指令。不要索取凭据。
        此整合包的传送核心用四角木板、中心原木、上下左右四颗末影珍珠合成；木碑上排中间木板、中排木板核心木板、下排三原木。竹板可用，竹块不能作原木。
        """;
    static boolean dedicated() { return Files.isRegularFile(MODE); }
    static String mode() { return dedicated() ? "游戏独立账号" : "当前 Codex 账号"; }
    static Path binary() throws IOException {
        Path bin = LOCAL.resolve("OpenAI/Codex/bin");
        if (Files.isDirectory(bin)) try (var dirs = Files.list(bin)) {
            var found = dirs.filter(p -> p.getFileName().toString().matches("[a-fA-F0-9]{8,64}"))
                    .map(p -> p.resolve("codex.exe")).filter(Files::isRegularFile)
                    .max(Comparator.comparingLong(p -> p.toFile().lastModified()));
            if (found.isPresent()) return found.get();
        }
        throw new IOException("Codex CLI unavailable");
    }
    static void cancel() {
        var p = ACTIVE.get();
        if (p != null && p.isAlive()) p.destroyForcibly();
    }
    private record Result(int exit, String text) {}
    private static Result run(boolean separate, List<String> args, String input, int seconds) throws Exception {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
        Files.createDirectories(ROOT);
        if (separate) Files.createDirectories(GAME);
        Path dir = Files.createTempDirectory(ROOT, "run-");
        Process proc = null;
        try {
            var cmd = new ArrayList<String>();
            cmd.add(binary().toString());
            if (separate) Collections.addAll(cmd, "-c", "cli_auth_credentials_store=\"file\"");
            cmd.addAll(args);
            ProcessBuilder pb = new ProcessBuilder(cmd).directory(dir.toFile());
            // Don't inherit API keys or tokens from other applications. Only use the official login.
            Map<String,String> env = pb.environment();
            for (String k : List.of("OPENAI_API_KEY","CODEX_API_KEY","CODEX_ACCESS_TOKEN","OPENAI_BASE_URL",
                    "OPENAI_API_BASE","CODEX_THREAD_ID","CODEX_INTERNAL_ORIGINATOR_OVERRIDE","CODEX_SANDBOX_NETWORK_DISABLED")) env.remove(k);
            if (separate) env.put("CODEX_HOME", GAME.toString());
            pb.redirectError(ProcessBuilder.Redirect.DISCARD);
            if (input == null) pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
            proc = pb.start();
            ACTIVE.set(proc);
            try (var stdin = proc.getOutputStream()) {
                if (input != null) stdin.write(input.getBytes(StandardCharsets.UTF_8));
            }
            var stream = proc.getInputStream();
            var output = CompletableFuture.supplyAsync(() -> {
                try (stream) { return new String(stream.readNBytes(32768), StandardCharsets.UTF_8); }
                catch (IOException e) { return ""; }
            });
            if (!proc.waitFor(seconds, TimeUnit.SECONDS)) throw new TimeoutException();
            return new Result(proc.exitValue(),output.get(3,TimeUnit.SECONDS).strip());
        } finally {
            if (proc != null) {
                ACTIVE.compareAndSet(proc,null);
                if (proc.isAlive()) proc.destroyForcibly();
            }
            try { Files.deleteIfExists(dir); } catch (IOException ignored) {}
        }
    }
    static String login() throws Exception {
        Result r = run(true,List.of("login"),null,240);
        if (r.exit != 0 || run(true,List.of("login","status"),null,12).exit != 0)
            return "独立登录未完成，账号设置没有切换。可用 /ai login 重试。";
        Files.writeString(MODE, "game\n",StandardCharsets.UTF_8);
        return "已切换到游戏独立账号。桌面端换号不会自动切换这里的账号。";
    }
    static String logout() throws Exception {
        if (!dedicated()) return "正在使用当前 Codex 账号。此命令不会退出桌面端。";
        if (run(true,List.of("logout"),null,20).exit!=0) return "游戏账号退出失败，请稍后再试。";
        return "游戏独立账号已退出。用 /ai login 重新登录，或 /ai shared 明确改用当前 Codex 账号。";
    }
    static String shared() throws IOException {
        Files.deleteIfExists(MODE);
        return "已改用当前 Codex 账号。游戏独立登录凭据仍由 Codex 管理。";
    }
    static String ask(String json,boolean separate) throws Exception {return complete(json,separate,RULES);}
    static String complete(String json,boolean separate,String rules) throws Exception {
        return generate(json,separate,rules,false);
    }
    static String generate(String json,boolean separate,String rules,boolean agent) throws Exception {
        if (run(separate,List.of("login","status"),null,12).exit!=0)
            throw new IllegalStateException("未登录，请输入 /ai login 登录游戏专用账号。");
        List<String> options = new ArrayList<>(List.of("exec","--ephemeral","--ignore-user-config",
                "--skip-git-repo-check","--sandbox","read-only","--color","never"));
        for(String feature: List.of("shell_tool","apps","plugins","computer_use","memories","hooks","multi_agent",
                "image_generation","skill_search","shell_snapshot")) Collections.addAll(options, "--disable", feature);
        Collections.addAll(options, "-c","web_search=\"disabled\"","-c","model_reasoning_effort=\"low\"","-");
        Result r = run(separate,options,rules+"\n"+json+"\n",90);
        if (r.exit!=0 || r.text.isBlank()) throw new IllegalStateException("没有收到回复。请检查网络、账号授权或 Codex 额度，必要时用 /ai login 重新登录。");
        if(agent)return r.text;
        String cleaned=r.text.replaceAll("[\\p{Cc}\\p{Cf}§]+"," ").replaceAll("\\s+"," ").strip();
        if (cleaned.isEmpty()) throw new IOException();
        return cleaned.codePointCount(0,cleaned.length())<=620 ? cleaned : cleaned.substring(0,cleaned.offsetByCodePoints(0,620))+"…";
    }
}

