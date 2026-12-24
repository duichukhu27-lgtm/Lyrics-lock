package com.lyricslock;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.SystemClock;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.function.IntConsumer;

/** The user's chosen picture or video, stored as one or more JPEG frames in app storage. */
final class Background {
    private static final int FPS = 10, MAX_SECONDS = 35, MAX_SIDE = 1280;

    static File dir(Context c) { return new File(c.getFilesDir(), "background"); }

    static void clear(Context c) { delete(dir(c)); }

    private static void delete(File f) {
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) delete(k);
        f.delete();
    }

    /** Slow for videos, so call off the main thread. The old background survives a failure. */
    static void save(Context c, Uri uri, IntConsumer percent) throws Exception {
        File tmp = new File(c.getFilesDir(), "background.tmp");
        delete(tmp);
        tmp.mkdirs();
        String type = c.getContentResolver().getType(uri);
        if (type != null && type.startsWith("video/")) {
            MediaMetadataRetriever r = new MediaMetadataRetriever();
            try {
                r.setDataSource(c, uri);
                long ms = Math.min(MAX_SECONDS * 1000L, Long.parseLong(
                        r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)));
                int total = (int) (ms * FPS / 1000), n = 0;
                for (int i = 0; i < total; i++) {
                    Bitmap b = r.getFrameAtTime(i * 1000000L / FPS,
                            MediaMetadataRetriever.OPTION_CLOSEST);
                    if (b != null) write(b, new File(tmp, String.format("%05d.jpg", n++)));
                    percent.accept((i + 1) * 100 / total);
                }
            } finally {
                r.release();
            }
        } else {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = c.getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, o);
            }
            o.inSampleSize = 1;
            while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > MAX_SIDE * 2) o.inSampleSize *= 2;
            o.inJustDecodeBounds = false;
            try (InputStream in = c.getContentResolver().openInputStream(uri)) {
                Bitmap b = BitmapFactory.decodeStream(in, null, o);
                if (b != null) write(b, new File(tmp, "00000.jpg"));
            }
        }
        String[] made = tmp.list();
        if (made == null || made.length == 0) throw new Exception("No picture found");
        delete(dir(c));
        if (!tmp.renameTo(dir(c))) throw new Exception("Could not save");
    }

    private static void write(Bitmap b, File f) throws Exception {
        float s = Math.min(1f, MAX_SIDE / (float) Math.max(b.getWidth(), b.getHeight()));
        if (s < 1) b = Bitmap.createScaledBitmap(b,
                Math.round(b.getWidth() * s), Math.round(b.getHeight() * s), true);
        try (FileOutputStream out = new FileOutputStream(f)) {
            b.compress(Bitmap.CompressFormat.JPEG, 88, out);
        }
    }

    private final Context context;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private File[] frames = new File[0];
    private long stamp = -1;
    private int index = -1;
    private Bitmap bitmap;

    /** Lyric colour picked from what is on screen. */
    int color = Color.rgb(255, 110, 110);

    Background(Context context) { this.context = context; }

    /** Draws the current frame; returns false if the user has not chosen a background. */
    boolean draw(Canvas c) {
        long now = dir(context).lastModified();
        if (now != stamp) {
            stamp = now;
            File[] f = dir(context).listFiles();
            frames = f == null ? new File[0] : f;
            Arrays.sort(frames);
            index = -1;
            bitmap = null;
            color = Color.rgb(255, 110, 110);
        }
        if (frames.length == 0) return false;
        int i = (int) (SystemClock.elapsedRealtime() * FPS / 1000 % frames.length);
        if (i != index) {
            Bitmap b = BitmapFactory.decodeFile(frames[i].getPath());
            if (b != null) {
                int target = pick(b);
                color = index < 0 ? target : blend(color, target, 0.15f);
                bitmap = b;
                index = i;
            }
        }
        if (bitmap == null) return false;
        float w = c.getWidth(), h = c.getHeight();
        float bw = bitmap.getWidth(), bh = bitmap.getHeight();
        // Tall media fills the screen; wider media is shown whole, on black.
        float s = bw / bh > 0.7f ? w / bw : Math.max(w / bw, h / bh);
        float left = (w - bw * s) / 2, top = (h - bh * s) / 2;
        c.drawBitmap(bitmap, null, new RectF(left, top, left + bw * s, top + bh * s), paint);
        c.drawColor(Color.argb(50, 0, 0, 0));
        return true;
    }

    /** A light shade of the picture's main colourful hue, or white for black-and-white art. */
    private static int pick(Bitmap b) {
        double x = 0, y = 0, weight = 0;
        float[] hsv = new float[3];
        int count = 0;
        for (int i = 0; i < 24; i++) {
            for (int j = 0; j < 24; j++) {
                Color.colorToHSV(b.getPixel(i * b.getWidth() / 24, j * b.getHeight() / 24), hsv);
                double w = hsv[1] * hsv[2];
                x += Math.cos(Math.toRadians(hsv[0])) * w;
                y += Math.sin(Math.toRadians(hsv[0])) * w;
                weight += w;
                count++;
            }
        }
        if (weight / count < 0.07) return Color.WHITE;
        float hue = (float) ((Math.toDegrees(Math.atan2(y, x)) + 360) % 360);
        return Color.HSVToColor(new float[] {hue, 0.4f, 1f});
    }

    private static int blend(int a, int b, float t) {
        return Color.rgb(
                Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }
}
