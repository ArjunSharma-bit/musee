package com.tunecard.nativeapp;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.Bundle;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;

/** Runs the real on-device encoder with a short, original synthesized stereo WAV. */
public final class ExportSmokeTest extends Instrumentation {
    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }
    @Override public void onStart() {
        Bundle result = new Bundle();
        File wav = null, mp4 = null;
        int code = Activity.RESULT_CANCELED;
        try {
            Context context = getTargetContext();
            wav = new File(context.getCacheDir(), "smoke-test.wav");
            writeWave(wav);
            Card.Song song = new Card.Song("Test signal", "TuneCard test", null, 2000);
            Card.Design design = new Card.Design(song, Arrays.asList(
                new Lyrics.Cue(0, "First test line"), new Lyrics.Cue(1000, "Second test line")),
                0, 0, 2000, false, 0);
            mp4 = new Exporter(context, new AtomicBoolean(false), (p, m) -> {})
                .render(Uri.fromFile(wav), design, Exporter.PRESETS[1]);
            verify(mp4);
            result.putString("stream", "\nTUNECARD_EXPORT_SMOKE_PASS\n");
            code = Activity.RESULT_OK;
        } catch (Throwable e) {
            result.putString("stream", "\nTUNECARD_EXPORT_SMOKE_FAIL\n" + android.util.Log.getStackTraceString(e));
        } finally {
            if (wav != null) wav.delete();
            if (mp4 != null) mp4.delete();
            finish(code, result);
        }
    }
    private static void writeWave(File file) throws IOException {
        int rate = 44100, frames = 2 * rate, bytes = frames * 4;
        ByteBuffer b = ByteBuffer.allocate(44 + bytes).order(ByteOrder.LITTLE_ENDIAN);
        b.put(new byte[]{'R','I','F','F'}).putInt(36 + bytes);
        b.put(new byte[]{'W','A','V','E','f','m','t',' '}).putInt(16);
        b.putShort((short)1).putShort((short)2).putInt(rate).putInt(rate * 4);
        b.putShort((short)4).putShort((short)16);
        b.put(new byte[]{'d','a','t','a'}).putInt(bytes);
        for (int i = 0; i < frames; i++) {
            double envelope = Math.min(1, Math.min(i / 2205.0, (frames - i) / 2205.0));
            b.putShort((short)(7000 * envelope * Math.sin(2 * Math.PI * 440 * i / rate)));
            b.putShort((short)(7000 * envelope * Math.sin(2 * Math.PI * 550 * i / rate)));
        }
        try (FileOutputStream out = new FileOutputStream(file)) { out.write(b.array()); }
    }
    private static void verify(File file) throws IOException {
        if (!file.isFile() || file.length() < 1000) throw new IOException("Missing MP4");
        MediaExtractor x = new MediaExtractor();
        try {
            x.setDataSource(file.getAbsolutePath());
            boolean video = false, audio = false;
            for (int i = 0; i < x.getTrackCount(); i++) {
                MediaFormat f = x.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (MediaFormat.MIMETYPE_VIDEO_AVC.equals(mime)) {
                    video = true;
                    if (f.getInteger(MediaFormat.KEY_WIDTH) != 1280 || f.getInteger(MediaFormat.KEY_HEIGHT) != 720)
                        throw new IOException("Unexpected video dimensions: " + f);
                } else if (MediaFormat.MIMETYPE_AUDIO_AAC.equals(mime)) {
                    audio = true;
                    if (f.getInteger(MediaFormat.KEY_CHANNEL_COUNT) != 2) throw new IOException("Expected stereo AAC");
                } else continue;
                long duration = f.getLong(MediaFormat.KEY_DURATION);
                if (duration < 1800000 || duration > 2300000) throw new IOException("Unexpected duration: " + duration);
                x.selectTrack(i);
                int count = 0;
                long last = -1;
                while (x.getSampleTime() >= 0) {
                    if (x.getSampleTime() < last) throw new IOException("Non-monotonic timestamps");
                    last = x.getSampleTime();
                    count++;
                    x.advance();
                }
                if (count < 30) throw new IOException("Too few samples: " + count);
                x.unselectTrack(i);
                // MediaExtractor remains at EOF until a new track is selected and seeked.
                // Re-open for the next track so its samples are counted from the beginning.
                x.release();
                x = new MediaExtractor();
                x.setDataSource(file.getAbsolutePath());
            }
            if (!video || !audio) throw new IOException("Expected H.264 and AAC tracks");
        } finally { x.release(); }
    }
}
