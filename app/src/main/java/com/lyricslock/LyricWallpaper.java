package com.lyricslock;

import android.content.ComponentName;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Typeface;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class LyricWallpaper extends WallpaperService {
    private static final int RED = Color.rgb(255, 110, 110);
    private static final Map<String, String> ICONS = new HashMap<>();
    static {
        String[][] pairs = {
            {"love", "❤"}, {"heart", "❤"}, {"you", "👤"}, {"head", "🧠"}, {"bed", "🛏"},
            {"night", "🌙"}, {"sun", "☀"}, {"fire", "🔥"}, {"eyes", "👀"}, {"rain", "🌧"},
            {"car", "🚗"}, {"home", "🏠"}, {"phone", "📱"}, {"time", "⏰"}, {"star", "⭐"},
            {"lost", "✈"}, {"dance", "💃"}, {"money", "💰"}, {"music", "🎵"}};
        for (String[] p : pairs) ICONS.put(p[0], p[1]);
    }

    @Override
    public Engine onCreateEngine() { return new LyricEngine(); }

    private class LyricEngine extends Engine {
        private final Handler main = new Handler(Looper.getMainLooper());
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint box = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint iconLayer = new Paint();
        private final Runnable frame = this::draw;
        private boolean visible;
        private String song = "";
        private List<Lyrics.Line> lines = new ArrayList<>();
        private String message = "Play something on Spotify";
        private long retryAt;

        LyricEngine() {
            text.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
            iconLayer.setColorFilter(new PorterDuffColorFilter(RED, PorterDuff.Mode.SRC_IN));
        }

        @Override
        public void onVisibilityChanged(boolean v) {
            visible = v;
            main.removeCallbacks(frame);
            if (v) draw();
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder h) {
            visible = false;
            main.removeCallbacks(frame);
        }

        private MediaController spotify() {
            try {
                MediaSessionManager m = getSystemService(MediaSessionManager.class);
                ComponentName me = new ComponentName(LyricWallpaper.this, MediaListener.class);
                for (MediaController c : m.getActiveSessions(me)) {
                    if ("com.spotify.music".equals(c.getPackageName())) return c;
                }
            } catch (SecurityException e) {
                message = "Open Lyrics Lock and allow music detection";
            }
            return null;
        }

        /** Returns the line to show, or null when there is nothing playing. */
        private String current(long[] timing) {
            MediaController c = spotify();
            if (c == null) return message;
            MediaMetadata md = c.getMetadata();
            PlaybackState st = c.getPlaybackState();
            if (md == null || st == null) return "Play something on Spotify";
            String title = md.getString(MediaMetadata.METADATA_KEY_TITLE);
            String artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST);
            if (title == null || artist == null) return "";
            String key = title + "\n" + artist;
            long now = SystemClock.elapsedRealtime();
            if (!key.equals(song) || (retryAt != 0 && now > retryAt)) {
                load(key, title, artist, md.getLong(MediaMetadata.METADATA_KEY_DURATION));
            }
            long pos = st.getPosition();
            if (st.getState() == PlaybackState.STATE_PLAYING) {
                pos += (long) ((now - st.getLastPositionUpdateTime()) * st.getPlaybackSpeed());
            }
            if (lines.isEmpty()) return message;
            int i = -1;
            while (i + 1 < lines.size() && lines.get(i + 1).ms <= pos) i++;
            if (i < 0) return "🎵";
            long end = i + 1 < lines.size() ? lines.get(i + 1).ms : lines.get(i).ms + 4000;
            timing[0] = pos - lines.get(i).ms;
            timing[1] = Math.max(1, Math.min(end - lines.get(i).ms, 5000));
            return lines.get(i).text;
        }

        private void load(String key, String title, String artist, long duration) {
            song = key;
            retryAt = 0;
            lines = new ArrayList<>();
            message = "Finding lyrics…";
            new Thread(() -> {
                try {
                    List<Lyrics.Line> found = Lyrics.fetch(title, artist, duration);
                    main.post(() -> {
                        if (!key.equals(song)) return;
                        lines = found;
                        message = found.isEmpty() ? "No synced lyrics for this song" : "";
                    });
                } catch (Exception e) {
                    main.post(() -> {
                        if (!key.equals(song)) return;
                        message = "Couldn't load lyrics";
                        retryAt = SystemClock.elapsedRealtime() + 10000;
                    });
                }
            }).start();
        }

        private void draw() {
            main.removeCallbacks(frame);
            if (!visible) return;
            long[] timing = {1, 1};
            String line = current(timing);
            SurfaceHolder h = getSurfaceHolder();
            Canvas c = h.lockCanvas();
            if (c != null) {
                try {
                    c.drawColor(Color.BLACK);
                    drawLine(c, line, timing[0] / (float) timing[1]);
                } finally {
                    h.unlockCanvasAndPost(c);
                }
            }
            main.postDelayed(frame, 50);
        }

        /** Words appear one by one; the newest one is highlighted. Wraps to the screen width. */
        private void drawLine(Canvas c, String line, float progress) {
            float size = c.getWidth() / 12f;
            text.setTextSize(size);
            float space = text.measureText(" "), max = c.getWidth() * 0.88f;
            String[] words = line.split("\\s+");
            int shown = Math.min(words.length, 1 + (int) (progress / 0.8f * words.length));

            List<List<Integer>> rows = new ArrayList<>();
            List<Float> widths = new ArrayList<>();
            for (int i = 0; i < shown; i++) {
                float w = width(words[i], size);
                int last = rows.size() - 1;
                if (last < 0 || widths.get(last) + space + w > max) {
                    rows.add(new ArrayList<>());
                    widths.add(w);
                    last++;
                } else {
                    widths.set(last, widths.get(last) + space + w);
                }
                rows.get(last).add(i);
            }

            float y = c.getHeight() * 0.5f - (rows.size() - 1) * size * 0.7f;
            for (int r = 0; r < rows.size(); r++) {
                float x = (c.getWidth() - widths.get(r)) / 2f;
                for (int i : rows.get(r)) {
                    String icon = icon(words[i]);
                    if (icon != null) {
                        c.saveLayer(null, iconLayer);
                        text.clearShadowLayer();
                        text.setColor(Color.WHITE);
                        c.drawText(icon, x, y, text);
                        c.restore();
                        x += text.measureText(icon) + size * 0.15f;
                    }
                    float w = text.measureText(words[i]);
                    boolean newest = i == shown - 1 && progress < 0.8f;
                    if (newest) {
                        box.setColor(RED);
                        c.drawRect(x - 6, y - size * 0.9f, x + w + 6, y + size * 0.25f, box);
                        text.clearShadowLayer();
                        text.setColor(Color.BLACK);
                    } else {
                        text.setShadowLayer(size * 0.35f, 0, 0, Color.RED);
                        text.setColor(RED);
                    }
                    c.drawText(words[i], x, y, text);
                    x += w + space;
                }
                y += size * 1.4f;
            }
        }

        private String icon(String word) {
            return ICONS.get(word.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z]", ""));
        }

        private float width(String word, float size) {
            String icon = icon(word);
            return text.measureText(word)
                    + (icon == null ? 0 : text.measureText(icon) + size * 0.15f);
        }
    }
}
