package com.yingjian.feiyi.feature.viewer;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import java.io.IOException;

final class GuqinAudio {
    enum Clip {
        STANDARD("正调音阶","zhengdiao.ogg","https://commons.wikimedia.org/wiki/File:Zheng_diao.ogg"),
        HARMONICS("泛音示范","fanyin.ogg","https://commons.wikimedia.org/wiki/File:Fanyin.ogg");

        final String label,file,source;

        Clip(String label,String file,String source) {
            this.label=label;
            this.file=file;
            this.source=source;
        }
    }

    private static final AudioAttributes ATTRIBUTES=new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build();

    private final Context context;
    private final AudioManager manager;
    private final Runnable onStateChanged,onError;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final AudioManager.OnAudioFocusChangeListener focusListener=change -> {
        if(change<0) main.post(this::stop);
    };
    private MediaPlayer player;
    private AudioFocusRequest focusRequest;
    private Clip active;
    private boolean focused,playing;

    GuqinAudio(Context context,Runnable onStateChanged,Runnable onError) {
        this.context=context;
        manager=context.getSystemService(AudioManager.class);
        this.onStateChanged=onStateChanged;
        this.onError=onError;
    }

    Clip active() { return active; }

    boolean isPlaying() { return playing; }

    void toggle(Clip clip) {
        boolean stopOnly=active==clip;
        stop();
        if(stopOnly) return;
        active=clip;
        MediaPlayer next=new MediaPlayer();
        player=next;
        next.setAudioAttributes(ATTRIBUTES);
        next.setOnPreparedListener(this::start);
        next.setOnCompletionListener(done -> { if(player==done) stop(); });
        next.setOnErrorListener((failed,what,extra) -> {
            if(player==failed) fail();
            return true;
        });
        try(AssetFileDescriptor asset=context.getAssets().openFd("viewer/guqin/"+clip.file)) {
            next.setDataSource(asset.getFileDescriptor(),asset.getStartOffset(),asset.getLength());
            next.prepareAsync();
            onStateChanged.run();
        } catch(IOException | RuntimeException error) {
            fail();
        }
    }

    private void start(MediaPlayer prepared) {
        if(prepared!=player) return;
        if(!requestFocus()) {
            fail();
            return;
        }
        try {
            prepared.start();
            playing=true;
            onStateChanged.run();
        } catch(IllegalStateException error) {
            fail();
        }
    }

    private boolean requestFocus() {
        if(manager==null) return false;
        int result;
        if(Build.VERSION.SDK_INT>=26) {
            focusRequest=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(ATTRIBUTES)
                    .setWillPauseWhenDucked(true)
                    .setOnAudioFocusChangeListener(focusListener,main)
                    .build();
            result=manager.requestAudioFocus(focusRequest);
        } else {
            result=manager.requestAudioFocus(focusListener,AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);
        }
        focused=result==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        return focused;
    }

    void stop() {
        if(player==null) return;
        MediaPlayer previous=player;
        player=null;
        active=null;
        playing=false;
        previous.release();
        if(focused) {
            if(Build.VERSION.SDK_INT>=26) manager.abandonAudioFocusRequest(focusRequest);
            else manager.abandonAudioFocus(focusListener);
        }
        focused=false;
        focusRequest=null;
        onStateChanged.run();
    }

    private void fail() {
        stop();
        onError.run();
    }
}
