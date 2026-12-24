package com.lyricslock;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private TextView status;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        deleteOld(new java.io.File(getFilesDir(), "background"));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(60, 60, 60, 60);

        status = new TextView(this);
        status.setTextSize(18);
        status.setGravity(Gravity.CENTER);
        box.addView(status);

        Button access = new Button(this);
        access.setText("1. Allow music detection");
        access.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        box.addView(access);

        Button set = new Button(this);
        set.setText("2. Set lock screen wallpaper");
        set.setOnClickListener(v -> {
            Intent i = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
            i.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    new ComponentName(this, LyricWallpaper.class));
            startActivity(i);
        });
        box.addView(set);
        Button aod = new Button(this);
        aod.setText("3. Start always-on mode");
        aod.setOnClickListener(v -> startActivity(new Intent(this, AlwaysOnActivity.class)));
        box.addView(aod);
        setContentView(box);
    }

    private static void deleteOld(java.io.File f) {
        java.io.File[] kids = f.listFiles();
        if (kids != null) for (java.io.File k : kids) deleteOld(k);
        f.delete();
    }

    @Override
    protected void onResume() {
        super.onResume();
        String on = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        boolean ok = on != null && on.contains(getPackageName() + "/");
        status.setText(ok ? "Music detection is on" : "Music detection is off");
    }
}
