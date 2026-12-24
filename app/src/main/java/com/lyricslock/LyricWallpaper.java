package com.lyricslock;

import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

public class LyricWallpaper extends WallpaperService {
    @Override
    public Engine onCreateEngine() {
        return new Engine() {
            private LyricDrawer drawer;

            @Override
            public void onSurfaceCreated(SurfaceHolder h) {
                drawer = new LyricDrawer(LyricWallpaper.this, h);
                drawer.setVisible(isVisible());
            }

            @Override
            public void onVisibilityChanged(boolean v) {
                if (drawer != null) drawer.setVisible(v);
            }

            @Override
            public void onSurfaceDestroyed(SurfaceHolder h) {
                if (drawer != null) drawer.setVisible(false);
                drawer = null;
            }
        };
    }
}
