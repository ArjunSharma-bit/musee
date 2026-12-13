import com.tunecard.nativeapp.Lyrics;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
public class LyricsTest {
  static void check(boolean b){if(!b)throw new AssertionError();}
  public static void main(String[] args)throws Exception{
    var l=Lyrics.parse("[offset:-100]\n[00:01.20][00:03.456]Hello\n[00:02]World");
    check(l.size()==3&&l.get(0).ms==1100&&l.get(2).ms==3356);check(Lyrics.active(l,1950,100)==0);check(Lyrics.active(l,2000,0)==1);check(Lyrics.active(l,0,0)==-1);
    var s=Lyrics.parse("1\n00:00:01,250 --> 00:00:02,200\nFirst line\nSecond line\n\n2\n00:00:03,000 --> 00:00:04,000\nNext");check(s.size()==2&&s.get(0).ms==1250&&s.get(0).endMs==2200&&s.get(0).text.equals("First line Second line"));
    check(Lyrics.parse("WEBVTT\n\n00:01.500 --> 00:03.000\nTest").get(0).ms==1500);
    check(Lyrics.parse(Lyrics.toLrc(l)).get(2).ms==3356);
    byte[] payload="\003eng\000Hello world".getBytes(StandardCharsets.UTF_8);ByteArrayOutputStream tag=new ByteArrayOutputStream();int n=payload.length+10;tag.write(new byte[]{'I','D','3',3,0,0,0,0,0,(byte)n,'U','S','L','T',0,0,0,(byte)payload.length,0,0});tag.write(payload);check(Lyrics.embedded(new ByteArrayInputStream(tag.toByteArray())).equals("Hello world"));
    System.out.println("Lyrics tests passed: LRC, offset, SRT, VTT, active cue, ID3 USLT.");
  }
}
