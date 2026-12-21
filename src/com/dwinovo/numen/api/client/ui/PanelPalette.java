// AIPlayer desktop workspace, adapted from Dwinovo/minecraft-numen 13d29b3 (LGPL-3.0-only).
package com.dwinovo.numen.api.client.ui;

/**
 * 新界面的颜色:一层 100% 不透明的底,上面只叠几档白(夜间)或黑(日间)的透明度,字三档灰,状态三色,一个强调色。
 * 层级靠叠加的透明度与发丝线,不靠另起颜色——换主题只换这一张表。
 *
 * @param panel  面板底(100% 不透明)
 * @param solid  不透明的面板色:名字胶囊、对话顶上的渐隐
 * @param s1     最淡的一层叠加:行悬停、侧栏底、输入框底
 * @param s2     中一层:选中行、她的气泡、按钮
 * @param s3     最深的一层:描边、滚动条
 * @param hair   发丝分隔线
 * @param text   正文
 * @param text2  次级字
 * @param text3  最淡的字(占位、时间、值)
 * @param ok     成功
 * @param waiting 等你
 * @param err    出错
 * @param accent 强调色(主人的气泡、勾、发送键)
 */
public record PanelPalette(int panel, int solid, int s1, int s2, int s3, int hair,
                           int text, int text2, int text3, int ok, int waiting, int err, int accent) {

    /** 工作区强调色。 */
    public static final int DEFAULT_ACCENT = 0xFF265C9E;
    /** 强调色底上的字。 */
    public static final int ON_ACCENT = 0xFFFFFFFF;

    public static PanelPalette of(boolean dark, int accent) {
        return dark
                ? new PanelPalette(0xFF1E1E1E,0xFF1E1E1E,0x0FFFFFFF,0x19FFFFFF,0x31FFFFFF,0x17FFFFFF,
                        0xFFF2F2F2,0xFFC0C0C0,0xFF9C9C9C,0xFF6FCE9A,0xFFE8B365,0xFFFF8581,0xFF4982C1)
                : new PanelPalette(0xFFFFFFFF,0xFFFFFFFF,0x07000000,0x0F000000,0x1C000000,0x12000000,
                        0xFF202020,0xFF515151,0xFF717171,0xFF137554,0xFFA55A12,0xFFBC3835,0xFF28588D);
    }

    /** 颜色 {@code argb} 的不透明度再乘 {@code k}(淡入淡出)。 */
    public static int fade(int argb, float k) {
        int a = Math.round((argb >>> 24) * Math.max(0f, Math.min(1f, k)));
        return (argb & 0xFFFFFF) | (a << 24);
    }
}
