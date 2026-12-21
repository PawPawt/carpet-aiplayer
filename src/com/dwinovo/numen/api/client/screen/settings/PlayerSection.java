package com.dwinovo.numen.api.client.screen.settings;

import com.dwinovo.numen.api.client.ui.NumenTheme;
import com.dwinovo.numen.api.client.ui.frame.Frame;
import com.dwinovo.numen.api.client.ui.part.Scroller;
import paipai.PlayerPreferences;

final class PlayerSection extends SectionPage {
    private final boolean voice;
    private final PlayerPreferences prefs = new PlayerPreferences();
    private final Scroller scroller = new Scroller();
    PlayerSection(Host host, boolean voice){super(host);this.voice=voice;}
    @Override String title(){return voice?"语音与按键":"AI 模型";}
    @Override protected void build(){}
    @Override void entered(){prefs.enter();}
    void stop(){prefs.close();}
    @Override protected void drawContent(Frame f, NumenTheme.Colors c, int mx, int my){
        int top=scroll(f,scroller,y+h);
        int end=prefs.draw(f,bodyX(),top,bodyW(),voice);
        scroller.end(f,end+12);
    }
}