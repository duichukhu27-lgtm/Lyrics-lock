package com.lyricslock;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;

/** Dim full-screen lyrics that stay lit, also over the lock screen. Back or double-tap closes. */
public class AlwaysOnActivity extends Activity implements SurfaceHolder.Callback {
    private LyricDrawer drawer;
    private long lastTap;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_FULLSCREEN);
        WindowManager.LayoutParams p = getWindow().getAttributes();
        p.screenBrightness = 0.08f;
        getWindow().setAttributes(p);

        SurfaceView view = new SurfaceView(this);
        view.getHolder().addCallback(this);
        view.setOnClickListener(v -> {
            long now = System.currentTimeMillis();
            if (now - lastTap < 400) finish();
            lastTap = now;
        });
        setContentView(view);
        view.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override public void surfaceCreated(SurfaceHolder h) {
        drawer = new LyricDrawer(this, h);
        drawer.setVisible(true);
    }
    @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int ht) {}
    @Override public void surfaceDestroyed(SurfaceHolder h) {
        drawer.setVisible(false);
    }
}
