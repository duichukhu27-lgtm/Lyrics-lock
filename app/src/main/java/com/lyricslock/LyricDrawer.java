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
import android.content.Context;
import android.view.SurfaceHolder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Draws the current Spotify lyric onto a surface; shared by the wallpaper and always-on mode. */
final class LyricDrawer {
    private static final Map<String, String> ICONS = new HashMap<>();
    static {
        String table = "love loving lover:❤;heart dil pyaar pyar ishq:❤;you your u tum tu:👤;i me my myself:🙋;we us our:👥;she her girl lady woman:👩;he him his boy man:👨;baby babe:👶;friend friends:🤝;king:🤴;queen:👸;angel:👼;devil demon hell:😈;god heaven pray:🙏;head mind brain think thought:🧠;eye eyes see look watch aankhein:👀;lips mouth:👄;kiss:💋;hand hands:✋;face:🙂;ear hear listen:👂;smile happy:😊;laugh:😂;cry crying tears tear:😢;sad sorry:😞;mad angry hate:😠;scared fear afraid:😨;crazy:🤪;night raat midnight moon chand:🌙;sun morning day:☀;star stars:⭐;sky cloud clouds:☁;rain baarish:🌧;snow cold ice:❄;fire burn burning hot:🔥;water ocean sea wave waves river:🌊;flower flowers rose:🌹;tree:🌳;world earth:🌍;light shine:✨;dark shadow:🌑;wind air:🍃;storm thunder:⚡;home house:🏠;bed sleep sleeping:🛏;dream dreams:💭;door:🚪;car drive driving:🚗;road way:🛣;city town:🏙;train:🚆;fly flying lost plane:✈;phone call:📱;time clock wait forever:⏰;money cash rich:💰;gold golden:🏆;diamond ring earrings:💎;crown:👑;key:🔑;letter:✉;book story:📖;music song:🎵;sing singing voice:🎤;dance dancing:💃;party:🎉;drink drunk wine:🍷;smoke:🚬;game play:🎮;run running:🏃;walk walking:🚶;fight war:⚔;gun shot:💥;die dead death:💀;blood:🩸;knife sword blade:🗡;break broke broken:💔;stop:✋;no never:🚫;yes:✅;magic:🪄;ghost:👻;butterfly:🦋;bird:🐦;snake:🐍;wolf:🐺;lion:🦁";
        for (String group : table.split(";")) {
            String[] pair = group.split(":");
            for (String word : pair[0].trim().split(" ")) ICONS.put(word, pair[1]);
        }
    }

    private final Context context;
    private final SurfaceHolder holder;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint box = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconLayer = new Paint();
    private final Background background;
    private int tint;
    private boolean onPicture;
    private final Runnable frame = this::draw;
    private boolean visible;
    private String song = "";
    private List<Lyrics.Line> lines = new ArrayList<>();
    private String message = "Play something on Spotify";
    private long retryAt;

    LyricDrawer(Context context, SurfaceHolder holder) {
        this.context = context;
        this.holder = holder;
        text.setTypeface(Typeface.create("casual", Typeface.BOLD));
        background = new Background(context);
    }

    void setVisible(boolean v) {
        visible = v;
        main.removeCallbacks(frame);
        if (v) draw();
    }

    private MediaController spotify() {
        try {
            MediaSessionManager m = context.getSystemService(MediaSessionManager.class);
            ComponentName me = new ComponentName(context, MediaListener.class);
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
        long[] timing = {100000, 100000};
        String line = current(timing);
        SurfaceHolder h = holder;
        Canvas c = h.lockCanvas();
        if (c != null) {
            try {
                c.drawColor(Color.BLACK);
                onPicture = background.draw(c);
                tint = background.color;
                iconLayer.setColorFilter(new PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_IN));
                drawLine(c, line, timing[0], timing[1]);
            } finally {
                h.unlockCanvasAndPost(c);
            }
        }
        main.postDelayed(frame, 25);
    }

    /** Words pop in one by one with a soft overshoot, then float gently. Always centred. */
    private void drawLine(Canvas c, String line, long elapsed, long duration) {
        float size = c.getWidth() / 12f;
        text.setTextSize(size);
        float space = text.measureText(" "), max = c.getWidth() * 0.86f;
        String[] words = line.split("\\s+");

        // Lay out the whole line first, so words don't shift as later ones arrive.
        List<List<Integer>> rows = new ArrayList<>();
        List<Float> widths = new ArrayList<>();
        for (int i = 0; i < words.length; i++) {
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

        float step = duration * 0.8f / words.length;
        float clock = SystemClock.uptimeMillis() / 1000f;
        float y = c.getHeight() * 0.5f - (rows.size() - 1) * size * 0.75f;
        for (int r = 0; r < rows.size(); r++) {
            float x = (c.getWidth() - widths.get(r)) / 2f;
            for (int i : rows.get(r)) {
                float full = width(words[i], size);
                float age = elapsed - i * step;
                if (age >= 0) {
                    float t = Math.min(1f, age / 450f);
                    float u = t - 1;
                    float pop = 1 + 2.4f * u * u * u + 1.4f * u * u; // ease-out with overshoot
                    float rise = (1 - pop) * size * 0.8f;
                    float bob = (float) Math.sin(clock * 2.2f + i * 0.8f) * size * 0.06f;
                    float tilt = (float) Math.sin(clock * 1.6f + i * 1.3f) * 2f
                            + (1 - t) * (i % 2 == 0 ? -9f : 9f);
                    c.save();
                    c.translate(x + full / 2, y + rise + bob);
                    c.rotate(tilt, 0, -size * 0.35f);
                    c.scale(0.5f + 0.5f * pop, 0.5f + 0.5f * pop, 0, -size * 0.35f);
                    boolean newest = age < step && duration < 100000;
                    drawWord(c, words[i], -full / 2, size, newest, (int) (255 * Math.min(1f, t * 2)));
                    c.restore();
                }
                x += full + space;
            }
            y += size * 1.5f;
        }
    }

    private void drawWord(Canvas c, String word, float x, float size, boolean newest, int alpha) {
        String icon = icon(word);
        if (icon != null) {
            iconLayer.setAlpha(alpha);
            float iw = text.measureText(icon);
            c.saveLayer(x - size, -size * 2, x + iw + size, size, iconLayer);
            text.clearShadowLayer();
            text.setColor(Color.WHITE);
            c.drawText(icon, x, 0, text);
            c.restore();
            x += iw + size * 0.15f;
        }
        float w = text.measureText(word);
        if (newest) {
            box.setColor(tint);
            box.setAlpha(alpha);
            c.drawRoundRect(x - 10, -size * 0.95f, x + w + 10, size * 0.3f,
                    size * 0.3f, size * 0.3f, box);
            text.clearShadowLayer();
            text.setColor(Color.BLACK);
        } else {
            // A dark halo keeps words readable on a picture; on black, glow instead.
            text.setShadowLayer(size * 0.35f, 0, 0, onPicture ? Color.BLACK : tint);
            text.setColor(tint);
        }
        text.setAlpha(alpha);
        c.drawText(word, x, 0, text);
    }

    private String icon(String word) {
        String w = word.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z]", "");
        String found = ICONS.get(w);
        if (found == null && w.endsWith("s")) found = ICONS.get(w.substring(0, w.length() - 1));
        return found;
    }

    private float width(String word, float size) {
        String icon = icon(word);
        return text.measureText(word)
                + (icon == null ? 0 : text.measureText(icon) + size * 0.15f);
    }
}
