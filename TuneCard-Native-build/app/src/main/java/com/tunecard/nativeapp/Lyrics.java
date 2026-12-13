package com.tunecard.nativeapp;

import java.util.*;
import java.util.regex.*;
import java.io.*;
import java.nio.charset.*;

/** Platform-independent lyric timeline and ID3v2 extraction. All cue times are milliseconds. */
public final class Lyrics {
    public static final class Cue {
        public final long ms,endMs; public final String text;
        public Cue(long ms, String text) { this(ms,Long.MAX_VALUE,text); }
        public Cue(long ms,long endMs,String text){this.ms=ms;this.endMs=endMs;this.text=text;}
    }
    private static final Pattern LRC=Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?\\]");
    private static final Pattern OFF=Pattern.compile("\\[offset:([+-]?\\d+)\\]",Pattern.CASE_INSENSITIVE);
    private static final Pattern ST=Pattern.compile("(?:(\\d+):)?(\\d{1,2}):(\\d{2})[,.](\\d{1,3})\\s*-->\\s*(?:(\\d+):)?(\\d{1,2}):(\\d{2})[,.](\\d{1,3}).*");
    public static List<Cue> parse(String raw) {
        ArrayList<Cue> out=new ArrayList<>(); if(raw==null)return out;
        raw=raw.replace("\ufeff","").replace("\r","");
        Matcher of=OFF.matcher(raw); long offset=0; if(of.find())try{offset=Long.parseLong(of.group(1));}catch(Exception ignored){}
        String[] lines=raw.split("\n",-1);
        for(int i=0;i<lines.length;i++){
            String line=lines[i]; Matcher m=LRC.matcher(line); ArrayList<Long> ts=new ArrayList<>(); int end=0;
            while(m.find()){ts.add(Long.parseLong(m.group(1))*60000+Long.parseLong(m.group(2))*1000+fraction(m.group(3)));end=m.end();}
            if(!ts.isEmpty()){String text=line.substring(end).replaceAll("<\\d+:\\d+(?:\\.\\d+)?>","").trim();for(long t:ts)out.add(new Cue(Math.max(0,t+offset),text));continue;}
            Matcher s=ST.matcher(line.trim()); if(s.matches()){
                long t=(s.group(1)==null?0:Long.parseLong(s.group(1))*3600000)+Long.parseLong(s.group(2))*60000+Long.parseLong(s.group(3))*1000+fraction(s.group(4));
                StringBuilder b=new StringBuilder(); while(i+1<lines.length&&!lines[i+1].trim().isEmpty()&&!ST.matcher(lines[i+1].trim()).matches()){if(b.length()>0)b.append(' ');b.append(lines[++i].trim());}
                long e=(s.group(5)==null?0:Long.parseLong(s.group(5))*3600000)+Long.parseLong(s.group(6))*60000+Long.parseLong(s.group(7))*1000+fraction(s.group(8));out.add(new Cue(t,Math.max(t,e),b.toString().replaceAll("<[^>]+>","")));
            }
        }
        out.sort(Comparator.comparingLong(c->c.ms));return out;
    }
    private static long fraction(String s){if(s==null)return 0;return Long.parseLong((s+"000").substring(0,3));}
    public static int active(List<Cue> cues,long ms,long offset){long t=ms-offset;int lo=0,hi=cues.size()-1,ans=-1;while(lo<=hi){int mid=(lo+hi)>>>1;if(cues.get(mid).ms<=t){ans=mid;lo=mid+1;}else hi=mid-1;}return ans;}
    public static String format(long ms){ms=Math.max(0,ms);return String.format(Locale.US,"%d:%02d",ms/60000,(ms/1000)%60);}
    public static String toLrc(List<Cue> cues){StringBuilder b=new StringBuilder();for(Cue c:cues)b.append(String.format(Locale.US,"[%02d:%02d.%03d]%s\n",c.ms/60000,c.ms/1000%60,c.ms%1000,c.text));return b.toString();}
    private static int sync(byte[] a,int n){return ((a[n]&127)<<21)|((a[n+1]&127)<<14)|((a[n+2]&127)<<7)|(a[n+3]&127);}
    private static int integer(byte[] a,int n){return ((a[n]&255)<<24)|((a[n+1]&255)<<16)|((a[n+2]&255)<<8)|(a[n+3]&255);}
    private static byte[] readN(InputStream in,int n)throws IOException{byte[] b=new byte[n];int p=0;while(p<n){int r=in.read(b,p,n-p);if(r<0)break;p+=r;}return p==n?b:Arrays.copyOf(b,p);}
    private static Charset charset(int enc){switch(enc){case 1:return StandardCharsets.UTF_16;case 2:return StandardCharsets.UTF_16BE;case 3:return StandardCharsets.UTF_8;default:return StandardCharsets.ISO_8859_1;}}
    private static int terminator(byte[] a,int p,int end,int enc){int step=(enc==1||enc==2)?2:1;for(int i=p;i+step<=end;i+=step)if(a[i]==0&&(step==1||a[i+1]==0))return i;return end;}
    /** Reads common uncompressed ID3v2.3/2.4 USLT and millisecond SYLT frames. */
    public static String embedded(InputStream in)throws IOException{
        byte[] h=readN(in,10);if(h.length<10||h[0]!='I'||h[1]!='D'||h[2]!='3'||h[3]<3||h[3]>4||(h[5]&0xc0)!=0)return "";
        int size=sync(h,6);if(size<=0||size>16*1024*1024)return "";byte[] a=readN(in,size);String plain="";
        for(int p=0;p+10<=a.length;){String id=new String(a,p,4,StandardCharsets.US_ASCII);int n=h[3]==4?sync(a,p+4):integer(a,p+4);int flags=a[p+9]&255;int st=p+10;if(n<=0||n>a.length-st)break;int end=st+n;p=end;if(flags!=0||n<5)continue;
            int enc=a[st]&255;if(enc>3)continue;int step=(enc==1||enc==2)?2:1;
            if(id.equals("USLT")){int k=terminator(a,st+4,end,enc)+step;if(k<end)plain=new String(a,k,end-k,charset(enc)).replace("\u0000","").trim();}
            if(id.equals("SYLT")&&n>=8&&a[st+4]==2){ArrayList<Cue> cues=new ArrayList<>();int k=terminator(a,st+6,end,enc)+step;while(k<end){int e=terminator(a,k,end,enc);if(e+step+4>end)break;String text=new String(a,k,e-k,charset(enc));long t=integer(a,e+step)&0xffffffffL;cues.add(new Cue(t,text));k=e+step+4;}if(!cues.isEmpty()){cues.sort(Comparator.comparingLong(c->c.ms));return toLrc(cues);}}
        }return plain;
    }
}
