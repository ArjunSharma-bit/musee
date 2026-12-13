package com.tunecard.nativeapp;

import android.graphics.*;
import android.text.*;
import java.util.*;

/** Shared by preview and export, in design units (960 x 540 or 540 x 960). */
public final class Card {
    public static final class Song {
        public final String title,artist; public final Bitmap cover; public final long duration;
        public Song(String t,String a,Bitmap b,long d){title=t;artist=a;cover=b;duration=d;}
    }
    public static final class Design {
        public final Song song; public final List<Lyrics.Cue> cues; public final long offset,start,end; public final boolean portrait; public final int theme;
        public Design(Song s,List<Lyrics.Cue> c,long o,long st,long en,boolean p,int t){song=s;cues=new ArrayList<>(c);offset=o;start=st;end=en;portrait=p;theme=t;}
    }
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final TextPaint tp=new TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    private final Typeface medium=Typeface.create("sans-serif-medium",Typeface.NORMAL), bold=Typeface.create("sans-serif",Typeface.BOLD), normal=Typeface.create("sans-serif",Typeface.NORMAL);
    private final Design d; private final int accent; private final int base;
    private final Map<String,StaticLayout> textCache=new LinkedHashMap<String,StaticLayout>(){protected boolean removeEldestEntry(Map.Entry<String,StaticLayout> e){return size()>80;}};
    public Card(Design d){this.d=d;accent=pickColor(d.song.cover,d.theme);base=blend(0xff10151c,accent,0.12f);}
    private static int blend(int a,int b,float f){return Color.rgb((int)(Color.red(a)*(1-f)+Color.red(b)*f),(int)(Color.green(a)*(1-f)+Color.green(b)*f),(int)(Color.blue(a)*(1-f)+Color.blue(b)*f));}
    private static int pickColor(Bitmap cover,int theme){if(theme==1)return 0xffffc695;if(theme==2)return 0xffc5bbff;if(cover==null)return 0xffbceccf;float[] hsv=new float[3];long r=0,g=0,b=0,n=0;for(int y=0;y<cover.getHeight();y+=Math.max(1,cover.getHeight()/16))for(int x=0;x<cover.getWidth();x+=Math.max(1,cover.getWidth()/16)){int c=cover.getPixel(x,y);Color.colorToHSV(c,hsv);if(hsv[1]>.17&&hsv[2]>.23){r+=Color.red(c);g+=Color.green(c);b+=Color.blue(c);n++;}}if(n==0)return 0xffbceccf;Color.colorToHSV(Color.rgb((int)(r/n),(int)(g/n),(int)(b/n)),hsv);hsv[1]=Math.max(.22f,Math.min(.46f,hsv[1]));hsv[2]=.98f;return Color.HSVToColor(hsv);}
    private void fill(Canvas c,float x,float y,float w,float h,float r,int color){p.setShader(null);p.setColor(color);c.drawRoundRect(x,y,x+w,y+h,r,r,p);}
    private void line(Canvas c,String text,float x,float y,float size,int color,Typeface face,float max){p.setShader(null);p.setColor(color);p.setTypeface(face);p.setTextSize(size);p.setTextAlign(Paint.Align.LEFT);String t=TextUtils.ellipsize(text,new TextPaint(p),max,TextUtils.TruncateAt.END).toString();c.drawText(t,x,y,p);}
    private void label(Canvas c,String text,float x,float y,int color){line(c,text,x,y,15,color,medium,800);}
    private void art(Canvas c,float x,float y,float s,double sec){RectF r=new RectF(x,y,x+s,y+s);Path path=new Path();path.addRoundRect(r,18,18,Path.Direction.CW);c.save();c.clipPath(path);Bitmap b=d.song.cover;if(b!=null){float scale=Math.max(s/b.getWidth(),s/b.getHeight());float bw=b.getWidth()*scale,bh=b.getHeight()*scale;p.setShader(null);p.setColor(Color.WHITE);c.drawBitmap(b,null,new RectF(x+(s-bw)/2,y+(s-bh)/2,x+(s+bw)/2,y+(s+bh)/2),p);}else{p.setShader(new LinearGradient(x,y,x+s,y+s,new int[]{accent,blend(accent,base,.74f),base},null,Shader.TileMode.CLAMP));c.drawRect(r,p);p.setShader(null);p.setColor(0x40ffffff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);for(int i=0;i<9;i++)c.drawCircle(x+s*.5f,y+s*.5f,s*(.12f+i*.045f),p);p.setStyle(Paint.Style.FILL);p.setColor(0xfff4f0e9);c.drawCircle(x+s*.5f,y+s*.5f,s*.09f,p);p.setColor(base);c.drawCircle(x+s*.5f,y+s*.5f,s*.024f,p);}c.restore();}
    private StaticLayout layout(String text,int width,float size,int color,Typeface face,int lines){String key=width+":"+size+":"+color+":"+lines+":"+text;StaticLayout old=textCache.get(key);if(old!=null)return old;TextPaint q=new TextPaint(tp);q.setTextSize(size);q.setColor(color);q.setTypeface(face);StaticLayout l=StaticLayout.Builder.obtain(text,0,text.length(),q,width).setIncludePad(false).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).setLineSpacing(2,1.0f).build();textCache.put(key,l);return l;}
    private void block(Canvas c,String text,float x,float y,int width,float size,int color,Typeface face,int lines){StaticLayout l=layout(text,width,size,color,face,lines);c.save();c.translate(x,y);l.draw(c);c.restore();}
    public void draw(Canvas c,int width,int height,long timeMs,float[] levels){float w=d.portrait?540:960,h=d.portrait?960:540;float s=Math.min(width/w,height/h);c.save();c.drawColor(0xff10151c);c.translate((width-w*s)/2,(height-h*s)/2);c.scale(s,s);double sec=timeMs/1000.0;float energy=0;if(levels!=null&&levels.length>0){for(float v:levels)energy+=v;energy/=levels.length;}
        p.setShader(new LinearGradient(0,0,w,h,new int[]{blend(base,accent,.12f),base,0xff090c11},null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);p.setShader(new RadialGradient(w*(.28f+(float)Math.sin(sec*.32)*.06f),h*.12f,w*.85f,new int[]{(Math.min(90,(int)(45+energy*40))<<24)|(accent&0xffffff),0x00000000},null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);p.setShader(null);
        float x=36,ax,ay,as,tx,ty,tw,ly,lx,lw,by;
        if(d.portrait){ax=52;ay=55;as=436;tx=52;ty=524;tw=436;lx=52;ly=641;lw=436;by=864;}
        else{ax=36;ay=44;as=314;tx=390;ty=51;tw=530;lx=390;ly=190;lw=530;by=453;}
        art(c,ax,ay,as,sec);
        label(c,"NOW PLAYING",tx,ty,accent);line(c,d.song.title,tx,ty+47,d.portrait?34:40,Color.WHITE,bold,tw);line(c,d.song.artist,tx,ty+78,22,0xffb5bbc2,normal,tw);
        int i=Lyrics.active(d.cues,timeMs,d.offset);
        if(!d.cues.isEmpty()){
            if(i>0)block(c,d.cues.get(i-1).text,lx,ly,(int)lw,19,0xffa0a5ad,medium,1);
            if(i>=0&&timeMs-d.offset<d.cues.get(i).endMs){long elapsed=timeMs-(d.cues.get(i).ms+d.offset);float lift=8*Math.max(0,1-elapsed/230f);block(c,d.cues.get(i).text,lx,ly+35+lift,(int)lw,d.portrait?32:34,Color.WHITE,bold,3);}
            else block(c,"♪",lx,ly+35,(int)lw,32,accent,bold,1);
            if(i+1<d.cues.size())block(c,d.cues.get(i+1).text,lx,ly+157,(int)lw,21,0xff9ba3ad,medium,1);
        }else{block(c,"♪",lx,ly+27,(int)lw,70,accent,medium,1);}
        float bx=d.portrait?52:36,bw=w-2*bx;int bars=64;float gap=bw/bars, bh=d.portrait?26:31;
        for(int k=0;k<bars;k++){float v=levels==null?(.12f+.14f*(float)Math.abs(Math.sin(k*.72+sec*4)*Math.cos(k*.24-sec))):levels[Math.min(levels.length-1,k*levels.length/bars)];float ht=4+Math.max(0,Math.min(1,v))*bh;fill(c,bx+k*gap,by-ht/2,Math.max(2,gap-3),ht,2,blend(accent,0xff434b53,.25f));}
        float pr=(float)Math.max(0,Math.min(1,(double)(timeMs-d.start)/Math.max(1,d.end-d.start)));float py=by+28;fill(c,bx,py,bw,4,2,0xff40474f);fill(c,bx,py,bw*pr,4,2,accent);line(c,Lyrics.format(timeMs-d.start),bx,py+25,15,0xffc0c5c9,normal,100);String end=Lyrics.format(d.end-d.start);p.setTypeface(normal);p.setTextSize(15);line(c,end,bx+bw-p.measureText(end),py+25,15,0xffc0c5c9,normal,100);c.restore();
    }
}
