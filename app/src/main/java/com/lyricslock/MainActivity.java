package com.lyricslock;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private TextView status;
    private static volatile boolean saving;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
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
        Button pick = new Button(this);
        pick.setText("Choose background (image or video)");
        pick.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("*/*");
            i.putExtra(Intent.EXTRA_MIME_TYPES, new String[] {"image/*", "video/*"});
            startActivityForResult(i, 1);
        });
        box.addView(pick);

        Button none = new Button(this);
        none.setText("Use plain black");
        none.setOnClickListener(v -> {
            Background.clear(this);
            status.setText("Background removed");
        });
        box.addView(none);
        setContentView(box);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != 1 || result != RESULT_OK || data == null || data.getData() == null) return;
        if (saving) return;
        saving = true;
        status.setText("Preparing background…");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(() -> {
            String done = "Background ready";
            try {
                Background.save(getApplicationContext(), data.getData(), p ->
                        runOnUiThread(() -> status.setText("Preparing background… " + p + "%")));
            } catch (Exception e) {
                done = "Couldn't use that file";
            }
            String message = done;
            runOnUiThread(() -> {
                saving = false;
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                status.setText(message);
            });
        }).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        String on = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        boolean ok = on != null && on.contains(getPackageName() + "/");
        if (!saving) status.setText(ok ? "Music detection is on" : "Music detection is off");
    }
}
