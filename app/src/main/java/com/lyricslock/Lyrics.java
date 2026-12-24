package com.lyricslock;

import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Fetches time-synced lyrics from lrclib.net. */
final class Lyrics {
    static final class Line {
        final long ms;
        final String text;
        Line(long ms, String text) { this.ms = ms; this.text = text; }
    }

    private static final Pattern LRC = Pattern.compile("\\[(\\d+):(\\d+(?:\\.\\d+)?)\\](.*)");

    static List<Line> parse(String lrc) {
        List<Line> out = new ArrayList<>();
        for (String raw : lrc.split("\n")) {
            Matcher m = LRC.matcher(raw.trim());
            if (!m.matches()) continue;
            long ms = Long.parseLong(m.group(1)) * 60000
                    + Math.round(Double.parseDouble(m.group(2)) * 1000);
            out.add(new Line(ms, m.group(3).trim()));
        }
        return out;
    }

    /** Returns an empty list if there are no synced lyrics; throws on network errors. */
    static List<Line> fetch(String title, String artist, long durationMs) throws Exception {
        Uri uri = Uri.parse("https://lrclib.net/api/search").buildUpon()
                .appendQueryParameter("track_name", title)
                .appendQueryParameter("artist_name", artist)
                .build();
        HttpURLConnection c = (HttpURLConnection) new URL(uri.toString()).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent", "LyricsLock/0.1");
        StringBuilder body = new StringBuilder();
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(c.getInputStream(), "UTF-8"))) {
            String s;
            while ((s = r.readLine()) != null) body.append(s);
        } finally {
            c.disconnect();
        }
        JSONArray hits = new JSONArray(body.toString());
        String best = null;
        double bestGap = Double.MAX_VALUE;
        for (int i = 0; i < hits.length(); i++) {
            JSONObject o = hits.getJSONObject(i);
            if (o.isNull("syncedLyrics")) continue;
            double gap = Math.abs(o.optDouble("duration", 0) - durationMs / 1000.0);
            if (gap < bestGap) {
                bestGap = gap;
                best = o.getString("syncedLyrics");
            }
        }
        return best == null ? new ArrayList<>() : parse(best);
    }
}
