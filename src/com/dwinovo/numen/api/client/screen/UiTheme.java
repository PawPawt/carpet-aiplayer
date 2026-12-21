// AIPlayer desktop workspace, adapted from Dwinovo/minecraft-numen 13d29b3 (LGPL-3.0-only).
package com.dwinovo.numen.api.client.screen;

import java.util.List;

/**
 * Numen 面板的配色:和 Telegram Desktop 一样只有日间、夜间两套,☰ 菜单里的夜间模式在两套之间切。
 * 颜色取自 Telegram 自带的主题(lib_ui 的 colors.palette、Day 蓝色版、night 主题),形状仍是 MC 的方角。
 *
 * <p>每个槽对应 Telegram 里的一个颜色:聊天区的背景({@code ground},Telegram 的聊天壁纸)和窗口底色
 * ({@code band}:左栏、抬头、资料页、设置页、菜单)是两回事;她的与主人的气泡、气泡里的时间、
 * 左栏选中行、强调色填充与强调色文字各有各的槽,不从别的颜色推。
 *
 * <p>All colours are ARGB.
 *
 * @param ground  聊天区底色(Telegram 聊天壁纸的主色)
 * @param dot     聊天区点纹
 * @param band    窗口底色(windowBg):左栏、抬头、资料页、设置页、菜单
 * @param onBand  窗口底色上的字
 * @param border  面板外框与分隔线
 * @param field   搜索框、输入框的底(filterInputInactiveBg)
 * @param cta     强调色填充(windowBgActive):按钮、未读数、发送键
 * @param onCta   强调色填充上的字
 * @param accent  强调色文字(windowActiveTextFg):@ 到的名字、回复条
 * @param aiFill  她的气泡(msgInBg)
 * @param ownFill 主人的气泡(msgOutBg)
 * @param inMeta  她的气泡里的时间(msgInDateFg)
 * @param outMeta 主人的气泡里的时间(msgOutDateFg)
 * @param active  左栏选中行(dialogsBgActive)
 * @param onActive 选中行上的字
 * @param serviceBg 服务消息的半透明底(msgServiceBg):日期牌、未读消息、清空记录之类的居中小条
 * @param serviceFg 服务消息的字(msgServiceFg)
 * @param botKbOver 指针移到消息下面的内联按钮上时叠的一层(msgBotKbOverBgAdd);按钮本身的底与字是 serviceBg、serviceFg
 * @param botKbRipple 按下内联按钮时漾开的那一圈(msgBotKbRippleBg)
 */
public record UiTheme(
        String id,
        int ground, int dot, int band, int onBand, int border,
        int text, int textDim, int field,
        int cta, int onCta, int accent,
        int aiFill, int ownFill, int inMeta, int outMeta,
        int active, int onActive,
        int reply, int ok, int run, int fail,
        int serviceBg, int serviceFg, int botKbOver, int botKbRipple) {

    public static final UiTheme LIGHT = new UiTheme("light",
            0xFFFFFFFF,0,0xFFF8F8F8,0xFF202020,0xFFE6E6E6,
            0xFF202020,0xFF6C6C6C,0xFFF5F5F5,0xFF242424,0xFFFFFFFF,0xFF28588D,
            0xFFFFFFFF,0xFFF2F2F2,0xFF646464,0xFF686868,0xFFEDEDED,0xFF222222,
            0xFF28588D,0xFF177A56,0xFFA55A12,0xFFBC3835,0x0C000000,0xFF444444,0x0A000000,0x12000000);
    public static final UiTheme DARK = new UiTheme("dark",
            0xFF1E1E1E,0,0xFF252525,0xFFF0F0F0,0xFF383838,
            0xFFF2F2F2,0xFFABABAB,0xFF292929,0xFF4982C1,0xFFFFFFFF,0xFF80B2E6,
            0xFF1E1E1E,0xFF303030,0xFFABABAB,0xFFA9A9A9,0xFF363636,0xFFF2F2F2,
            0xFF80B2E6,0xFF6FCE9A,0xFFE8B365,0xFFFF8581,0x14FFFFFF,0xFFE5E5E5,0x0AFFFFFF,0x12FFFFFF);

    public static final List<UiTheme> ALL = List.of(LIGHT, DARK);

    private static UiTheme current = LIGHT;

    public static UiTheme current() { return current; }

    /** 按 id 换主题;认不出的 id(存档里还记着已经删掉的旧主题)落回日间。 */
    public static void set(String id) {
        for (UiTheme t : ALL) {
            if (t.id().equals(id)) { current = t; return; }
        }
        current = LIGHT;
    }

    // ---- 由上面的槽推出来的几样:只是深浅一档的变化,不是新的颜色 ----

    /** 夜间还是日间:按聊天区底色的亮度判,☰ 菜单的夜间模式也按它说现在是哪边。 */
    public boolean isDark() {
        int r = (ground >> 16) & 0xFF, g = (ground >> 8) & 0xFF, b = ground & 0xFF;
        return (r * 3 + g * 6 + b) / 10 < 96;
    }

    /** Faintest text tier (placeholders, pending items, empty-state hints). */
    public int faint() { return mix(textDim, field, 0.5f); }
    /** 窗口底色上的淡字(抬头第二行、人设名)。 */
    public int onBandFaint() { return mix(onBand, band, 0.5f); }
    /** 窗口底色上的一块"纸面"(资料卡、设置里的分区底):比底色深浅一档。 */
    public int surface() { return isDark() ? mix(band, 0xFFFFFFFF, 0.04f) : mix(band, 0xFF000000, 0.03f); }
    /** 指针悬停的行(windowBgOver)。 */
    public int over() { return isDark() ? mix(band, 0xFFFFFFFF, 0.05f) : mix(band, 0xFF000000, 0.055f); }
    /** Queued prompt: a half-present owner bubble. */
    public int queuedFill() { return (ownFill & 0xFFFFFF) | 0x80000000; }
    /** Sidebar card (plan panel): a fainter wash of the same tone. */
    public int cardFill() { return isDark() ? 0x14FFFFFF : (border & 0xFFFFFF) | 0x16000000; }

    /** Per-channel RGB mix of {@code a} toward {@code b} by {@code t}; alpha forced opaque. */
    public static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int gr = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return 0xFF000000 | (r << 16) | (gr << 8) | bl;
    }

    // ---- 选择的持久化归 ClientPrefs;这里只管颜色 ----

    /** 客户端启动:把主人存的主题应用上。 */
    public static void init(java.nio.file.Path numenConfigDir) {
        com.dwinovo.numen.api.client.data.ClientPrefs.init(numenConfigDir);
        set(com.dwinovo.numen.api.client.data.ClientPrefs.theme());
    }

    /** 主题选择器的入口:切换并记住。 */
    public static void select(String id) {
        set(id);
        com.dwinovo.numen.api.client.data.ClientPrefs.setTheme(id);
    }
}
