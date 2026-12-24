package com.lyricslock;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;

/**
 * Cute icons drawn in code. Hearts, stars, moons, suns, clouds, drops, flames and flowers are
 * little characters with faces; every other emoji sits in a pastel sticker bubble.
 */
final class Kawaii {
    private static final int INK = Color.rgb(74, 40, 60);
    private static final int BLUSH = Color.rgb(255, 120, 150);
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int alpha;

    /** Draws an icon centred on (x, y) with radius r. */
    void draw(Canvas c, String icon, float x, float y, float r, int alpha) {
        this.alpha = alpha;
        c.save();
        c.translate(x, y);
        float beat = 1 + 0.05f * (float) Math.sin(SystemClock.uptimeMillis() / 180.0);
        c.scale(beat, beat);
        switch (icon) {
            case "❤": blob(c, heart(r), r, Color.rgb(255, 143, 171)); face(c, r, 0); break;
            case "⭐": blob(c, star(r), r, Color.rgb(255, 221, 110)); face(c, r * 0.75f, r * 0.08f); break;
            case "🌙": blob(c, circle(r * 0.85f), r, Color.rgb(255, 240, 170)); face(c, r, 0); break;
            case "☀": sun(c, r); face(c, r * 0.9f, 0); break;
            case "☁": blob(c, cloud(r), r, Color.rgb(215, 235, 255)); face(c, r * 0.85f, r * 0.15f); break;
            case "💧":
            case "🌧": blob(c, drop(r), r, Color.rgb(150, 210, 255)); face(c, r * 0.85f, r * 0.2f); break;
            case "🔥": blob(c, drop(r), r, Color.rgb(255, 165, 100)); face(c, r * 0.85f, r * 0.2f); break;
            case "🌹":
            case "🌸": flower(c, r); face(c, r * 0.65f, 0); break;
            default: bubble(c, icon, r);
        }
        sparkle(c, r * 0.95f, -r * 0.8f, r * 0.22f);
        c.restore();
    }

    private void fill(int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setAlpha(alpha);
    }

    private void line(int color, float width) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
        p.setAlpha(alpha);
    }

    /** A shape with a white sticker edge. */
    private void blob(Canvas c, Path shape, float r, int color) {
        line(Color.WHITE, r * 0.28f);
        c.drawPath(shape, p);
        fill(color);
        c.drawPath(shape, p);
    }

    /** Big shiny eyes, rosy cheeks and a tiny smile. */
    private void face(Canvas c, float r, float dy) {
        boolean blink = SystemClock.uptimeMillis() % 3200 < 130;
        for (int side = -1; side <= 1; side += 2) {
            float ex = side * r * 0.32f;
            if (blink) {
                line(INK, r * 0.08f);
                c.drawLine(ex - r * 0.11f, dy, ex + r * 0.11f, dy, p);
            } else {
                fill(INK);
                c.drawCircle(ex, dy, r * 0.14f, p);
                fill(Color.WHITE);
                c.drawCircle(ex + r * 0.05f, dy - r * 0.05f, r * 0.055f, p);
            }
            fill(BLUSH);
            p.setAlpha(alpha * 3 / 5);
            c.drawOval(side * r * 0.54f - r * 0.13f, dy + r * 0.12f,
                    side * r * 0.54f + r * 0.13f, dy + r * 0.27f, p);
        }
        line(INK, r * 0.07f);
        c.drawArc(-r * 0.11f, dy + r * 0.03f, r * 0.11f, dy + r * 0.23f, 20, 140, false, p);
    }

    private void bubble(Canvas c, String icon, float r) {
        fill(Color.WHITE);
        c.drawCircle(0, 0, r, p);
        fill(Color.rgb(255, 214, 228));
        c.drawCircle(0, 0, r * 0.86f, p);
        fill(Color.BLACK);
        p.setTextSize(r * 1.05f);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(icon, 0, r * 0.36f, p);
        p.setTextAlign(Paint.Align.LEFT);
        fill(BLUSH);
        c.drawCircle(-r * 0.55f, r * 0.45f, r * 0.13f, p);
        c.drawCircle(r * 0.55f, r * 0.45f, r * 0.13f, p);
    }

    private void sun(Canvas c, float r) {
        line(Color.rgb(255, 190, 80), r * 0.14f);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            c.drawLine((float) Math.cos(a) * r * 0.9f, (float) Math.sin(a) * r * 0.9f,
                    (float) Math.cos(a) * r * 1.1f, (float) Math.sin(a) * r * 1.1f, p);
        }
        blob(c, circle(r * 0.7f), r * 0.7f, Color.rgb(255, 215, 90));
    }

    private void flower(Canvas c, float r) {
        fill(Color.rgb(255, 175, 205));
        for (int i = 0; i < 5; i++) {
            double a = i * Math.PI * 2 / 5 - Math.PI / 2;
            c.drawCircle((float) Math.cos(a) * r * 0.6f, (float) Math.sin(a) * r * 0.6f, r * 0.45f, p);
        }
        fill(Color.rgb(255, 236, 150));
        c.drawCircle(0, 0, r * 0.55f, p);
    }

    private void sparkle(Canvas c, float x, float y, float r) {
        Path s = new Path();
        s.moveTo(x, y - r);
        s.quadTo(x, y, x + r, y);
        s.quadTo(x, y, x, y + r);
        s.quadTo(x, y, x - r, y);
        s.quadTo(x, y, x, y - r);
        fill(Color.WHITE);
        c.drawPath(s, p);
    }

    private static Path circle(float r) {
        Path s = new Path();
        s.addCircle(0, 0, r, Path.Direction.CW);
        return s;
    }

    private static Path heart(float r) {
        Path s = new Path();
        s.moveTo(0, r * 0.9f);
        s.cubicTo(-r * 1.5f, -r * 0.1f, -r * 0.8f, -r * 1.25f, 0, -r * 0.45f);
        s.cubicTo(r * 0.8f, -r * 1.25f, r * 1.5f, -r * 0.1f, 0, r * 0.9f);
        s.close();
        return s;
    }

    private static Path star(float r) {
        Path s = new Path();
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5 - Math.PI / 2;
            float d = i % 2 == 0 ? r * 1.1f : r * 0.65f;
            float x = (float) Math.cos(a) * d, y = (float) Math.sin(a) * d;
            if (i == 0) s.moveTo(x, y); else s.lineTo(x, y);
        }
        s.close();
        return s;
    }

    private static Path cloud(float r) {
        Path s = circle(r * 0.62f);
        Path side = new Path();
        side.addCircle(-r * 0.6f, r * 0.2f, r * 0.45f, Path.Direction.CW);
        side.addCircle(r * 0.6f, r * 0.2f, r * 0.45f, Path.Direction.CW);
        s.op(side, Path.Op.UNION);
        return s;
    }

    private static Path drop(float r) {
        Path s = new Path();
        s.moveTo(0, -r * 1.1f);
        s.cubicTo(r * 0.3f, -r * 0.6f, r * 0.9f, -r * 0.2f, r * 0.9f, r * 0.25f);
        s.cubicTo(r * 0.9f, r * 1.3f, -r * 0.9f, r * 1.3f, -r * 0.9f, r * 0.25f);
        s.cubicTo(-r * 0.9f, -r * 0.2f, -r * 0.3f, -r * 0.6f, 0, -r * 1.1f);
        s.close();
        return s;
    }
}
