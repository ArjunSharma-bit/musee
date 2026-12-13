#!/usr/bin/env python3
"""Desktop reference only: original synthesized audio + high-resolution card, not Android output.
Requires Python 3, numpy, Pillow, ffmpeg and DejaVu fonts. No external music/artwork.
"""
import argparse, math, subprocess, tempfile, wave
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont

p=argparse.ArgumentParser();p.add_argument('--out',default='TuneCard-HD-reference.mp4');p.add_argument('--still',default='TuneCard-HD-reference.png');args=p.parse_args()
W,H,FPS,DUR,SR=1920,1080,30,8,48000
accent=(188,236,207); text=(245,248,246); muted=(160,172,180)
fontroot=Path('/usr/share/fonts/truetype/dejavu')
def font(size,bold=False): return ImageFont.truetype(str(fontroot/('DejaVuSans-Bold.ttf' if bold else 'DejaVuSans.ttf')),size*2)
fonts={(s,b):font(s,b) for s,b in [(14,True),(16,False),(20,False),(23,False),(35,True),(39,True)]}
rng=np.random.default_rng(16); n=SR*DUR; t=np.arange(n)/SR; audio=np.zeros(n); beat=.5
for k in range(16):
    st=int(k*beat*SR); seg=np.arange(min(n-st,int(SR*.48)))/SR
    note=[110,130.813,164.814,146.832][(k//4)%4]
    env=np.minimum(1,seg/.016)*np.exp(-seg*5.4)
    audio[st:st+len(seg)]+=.22*env*(np.sin(2*np.pi*note*seg)+.25*np.sin(4*np.pi*note*seg))
    if k%2==0:
        kick=np.exp(-seg*27)*np.sin(2*np.pi*(46*seg+36*(1-np.exp(-seg*19))/19));audio[st:st+len(seg)]+=.24*kick
    if k%2:
        hat=rng.normal(0,1,len(seg))*np.exp(-seg*90);audio[st:st+len(seg)]+=.04*hat
for i,freq in enumerate([220,261.626,329.628,293.665,246.942,329.628,392,329.628]):
    st=int(i*SR); seg=np.arange(SR)/SR; env=np.minimum(1,seg/.025)*np.minimum(1,(1-seg)/.15)*np.exp(-seg*1.8)
    audio[st:st+SR]+=.11*env*(np.sin(2*np.pi*freq*seg)+.32*np.sin(2*np.pi*freq*2*seg))
fade=np.minimum(1,t/.05)*np.minimum(1,(DUR-t)/.15);audio*=fade;audio=audio/(max(1,np.max(np.abs(audio))/.92));stereo=np.stack([audio,audio*.98+.012*np.sin(2*np.pi*220*t)*fade],axis=1)
# Background field, rendered natively at 1920x1080 (not an upscale).
y,x=np.mgrid[0:H,0:W].astype(np.float32);x/=W;y/=H;base=np.array([13,18,24]); a=np.array([43,65,61]);mix=np.clip(1-(x*.55+y*.7),0,1)**1.4
background=(base+mix[...,None]*(a-base)).astype(np.uint8);del mix
S=628; yy,xx=np.mgrid[0:S,0:S].astype(np.float32);xx/=S;yy/=S; grad=(xx*.45+yy*.55)[...,None]; artwork=np.clip(np.array([190,220,193])*(1-grad)+np.array([26,52,59])*grad,0,255).astype(np.uint8)
art=Image.fromarray(artwork);d=ImageDraw.Draw(art,'RGBA');cx,cy=S/2,S/2
for k in range(9):
    r=S*(.12+k*.045);d.ellipse((cx-r,cy-r,cx+r,cy+r),outline=(255,255,255,60),width=4)
r=S*.09;d.ellipse((cx-r,cy-r,cx+r,cy+r),fill=(245,242,232,255));r=S*.024;d.ellipse((cx-r,cy-r,cx+r,cy+r),fill=(24,38,37,255));mask=Image.new('L',(S,S));ImageDraw.Draw(mask).rounded_rectangle((0,0,S-1,S-1),radius=36,fill=255)
lyrics=[(0.0,'A little light in the city'),(2.0,'Let the night move slowly'),(4.0,'Every street feels like a song'),(6.0,'Carry the moment home')]
def drawtext(draw,xy,s,size,color,b=False):draw.text(tuple(int(v*2) for v in xy),s,font=fonts[(size,b)],fill=color,anchor='lt')
def draw_frame(i,levels):
    sec=i/FPS;im=Image.fromarray(background.copy());im.paste(art,(72,88),mask);d=ImageDraw.Draw(im)
    drawtext(d,(390,50),'N O W   P L A Y I N G',14,accent,True);drawtext(d,(390,88),'Afterlight',39,text,True);drawtext(d,(390,143),'TuneCard  /  original demo',23,muted)
    idx=min(len(lyrics)-1,int(sec//2));
    if idx>0: drawtext(d,(390,190),lyrics[idx-1][1],20,muted)
    lift=8*max(0,1-(sec-lyrics[idx][0])/.23)
    drawtext(d,(390,226+lift),lyrics[idx][1],35,text,True)
    if idx+1<len(lyrics): drawtext(d,(390,347),lyrics[idx+1][1],20,muted)
    begin=int(i*SR/FPS);end=int((i+1)*SR/FPS);splits=np.array_split(audio[begin:end],48);vals=np.array([min(1,np.sqrt(np.mean(z*z))*2.4) for z in splits]);levels[:]=.35*levels+.65*vals
    for k in range(64):
        bh=4+levels[k*48//64]*31;bx=36+k*888/64;d.rounded_rectangle((int(bx*2),int((453-bh/2)*2),int((bx+10.8)*2),int((453+bh/2)*2)),radius=4,fill=(153,194,174))
    d.rounded_rectangle((72,962,1848,970),radius=4,fill=(62,71,78));d.rounded_rectangle((72,962,int(72+1776*(sec/DUR)),970),radius=4,fill=accent)
    drawtext(d,(36,502),f'0:{int(sec):02d}',16,muted);drawtext(d,(884,502),'0:08',16,muted)
    return im
with tempfile.TemporaryDirectory() as td:
    wav=str(Path(td)/'original.wav');
    with wave.open(wav,'wb') as w:w.setnchannels(2);w.setsampwidth(2);w.setframerate(SR);w.writeframes((np.clip(stereo,-1,1)*32767).astype('<i2').tobytes())
    cmd=['ffmpeg','-hide_banner','-loglevel','error','-y','-f','rawvideo','-pix_fmt','rgb24','-s',f'{W}x{H}','-r',str(FPS),'-i','pipe:0','-i',wav,'-c:v','libx264','-preset','fast','-crf','15','-maxrate','8M','-bufsize','16M','-pix_fmt','yuv420p','-c:a','aac','-b:a','320k','-movflags','+faststart','-t',str(DUR),'-threads','4',args.out]
    proc=subprocess.Popen(cmd,stdin=subprocess.PIPE);levels=np.zeros(48)
    for i in range(FPS*DUR):
        im=draw_frame(i,levels)
        if i==FPS*3:im.save(args.still)
        proc.stdin.write(im.tobytes())
    proc.stdin.close();ret=proc.wait();assert ret==0,ret
