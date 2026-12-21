package com.dwinovo.numen.api.client.ui.mc;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.*;
import net.minecraft.*;

/** Client-only proportional text. The game font and the system font installation are never changed. */
public final class DesktopType {
    private static final int CELL=44, GRID=32, SIDE=CELL*GRID, BASELINE=33;
    private static final float SCALE=4f;
    private static final class Face {
        final Font latin, han, fallback;
        Face(boolean bold){
            int style=bold?Font.BOLD:Font.PLAIN;
            latin=new Font("Segoe UI",style,36);
            han=new Font("Microsoft YaHei UI",style,33);
            fallback=new Font("Dialog",style,34);
        }
        Font font(int cp){
            if(cp<0x250&&latin.canDisplay(cp))return latin;
            return han.canDisplay(cp)?han:fallback;
        }
    }
    private record Glyph(int cell,float advance){}
    private static final LinkedHashMap<Integer,Glyph> atlas=new LinkedHashMap<>(256,.75f,true);
    private static final Map<Integer,Float> metrics=new HashMap<>();
    private static final class Raster {
        final Face normal=new Face(false), bold=new Face(true);
        final BufferedImage tile=new BufferedImage(CELL,CELL,BufferedImage.TYPE_INT_ARGB);
        final Graphics2D pen=tile.createGraphics();
        final Quads batch=new Quads();
        final class_2960 location=new class_2960("aiplayer","dynamic/workspace_type");
        class_1043 tex;
        Raster(){
            pen.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            pen.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            pen.setBackground(new java.awt.Color(0,true));
            pen.setColor(java.awt.Color.WHITE);
        }
        void ensure(){
            var mgr=class_310.method_1551().method_1531();
            if(tex!=null&&mgr.method_34590(location,class_1047.method_4540())==tex&&tex.method_4525()!=null)return;
            atlas.clear();
            tex=new class_1043(new class_1011(SIDE,SIDE,true));
            tex.method_4527(true,false);
            mgr.method_4616(location,tex);
        }
        float advance(int key){
            Float old=metrics.get(key);
            if(old!=null)return old;
            int cp=key&0x1fffff;
            Font font=(key>0x1fffff?bold:normal).font(cp);
            float value=(float)font.getStringBounds(Character.toString(cp),pen.getFontRenderContext()).getWidth()/SCALE;
            if(metrics.size()>8192)metrics.clear();
            metrics.put(key,value);
            return value;
        }
        Glyph bake(int key){
            int cell=atlas.size();
            if(cell>=GRID*GRID){
                var it=atlas.entrySet().iterator();cell=it.next().getValue().cell;it.remove();
            }
            int cp=key&0x1fffff;
            pen.clearRect(0,0,CELL,CELL);
            pen.setFont((key>0x1fffff?bold:normal).font(cp));
            pen.drawString(Character.toString(cp),3,BASELINE);
            class_1011 image=tex.method_4525();
            int sx=cell%GRID*CELL, sy=cell/GRID*CELL;
            for(int j=0;j<CELL;j++)for(int i=0;i<CELL;i++)
                image.method_4305(sx+i,sy+j,tile.getRGB(i,j)|0xffffff);
            tex.method_23207();
            image.method_22619(0,sx,sy,sx,sy,CELL,CELL,true,false,false,false);
            Glyph result=new Glyph(cell,advance(key));atlas.put(key,result);return result;
        }
    }
    private static Raster raster;
    private static boolean unavailable;
    private DesktopType(){}
    public static boolean enabled(){
        if(unavailable)return false;
        if(raster==null)try{
            raster=new Raster();
            if(!raster.normal.font(0x6a21).canDisplay(0x6a21)){unavailable=true;return false;}
        }catch(RuntimeException|LinkageError|java.awt.AWTError e){unavailable=true;return false;}
        return true;
    }
    public static int width(String value){
        float dx=0;int style=0;
        for(int i=0;i<value.length();){
            int cp=value.codePointAt(i);i+=Character.charCount(cp);
            if(cp==167&&i<value.length()){
                char code=Character.toLowerCase(value.charAt(i++));
                if(code=='l')style=0x200000;else if(code=='r'||Character.digit(code,16)>=0)style=0;
            }else if(cp>=32)dx+=raster.advance(cp|style);
        }
        return Math.round(dx);
    }
    public static void draw(class_332 g,String value,int x,int y,int color){
        if(value.isEmpty()||((color>>>24)<4))return;
        Raster r=raster;r.ensure();
        int ink=color,style=0;
        var mat=g.method_51448().method_23760().method_23761();
        boolean begun=false;
        float dx=0;
        try{
            for(int i=0;i<value.length();){
                int cp=value.codePointAt(i);i+=Character.charCount(cp);
                if(cp==167&&i<value.length()){
                    char code=Character.toLowerCase(value.charAt(i++));
                    if(code=='l')style=0x200000;
                    else if(code=='r'||Character.digit(code,16)>=0){
                        if(begun){r.batch.end();begun=false;}
                        style=0;ink=color;
                        if(code!='r'){
                            var fmt=class_124.method_544(code);
                            if(fmt!=null&&fmt.method_532()!=null)ink=(color&0xff000000)|fmt.method_532();
                        }
                    }
                    continue;
                }
                if(cp<32)continue;
                int key=cp|style;
                if(Character.isWhitespace(cp)){dx+=r.advance(key);continue;}
                Glyph glyph=atlas.get(key);
                if(glyph==null){
                    if(begun){r.batch.end();begun=false;}
                    glyph=r.bake(key);
                }
                if(!begun){r.batch.begin(mat,r.location,ink);begun=true;}
                float u=(glyph.cell%GRID*CELL+0.5f)/SIDE, v=(glyph.cell/GRID*CELL+0.5f)/SIDE;
                float left=x+dx-2.5f/SCALE, top=y-0.875f, span=(CELL-1)/SCALE, uv=(CELL-1f)/SIDE;
                r.batch.rect(left,top,left+span,top+span,u,v,u+uv,v+uv);
                dx+=glyph.advance;
            }
        }finally{if(begun)r.batch.end();}
    }
}