package com.rumbland;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Video-Modell + Toleranter Parser fuer die verschiedenen API-Item-Formen. */
public class V {

    public static class Stream {
        public String url;
        public int res;          // 0 = unbekannt/HLS
        public int kbps;
        public String quality;   // "720p"
        public String type;      // "mp4" | "hls"
    }

    public long fid;
    public String permalink;
    public String title = "";
    public String thumb = "";
    public String pageUrl = "";       // vollstaendige Video-Seite
    public int duration;              // Sekunden
    public long views;
    public boolean isShort;
    public boolean isLive;

    // Kanal/Autorschaft
    public String channelName = "";
    public String channelRelUrl = ""; // "/c/WWE" oder "/user/X"
    public String channelType = "";   // "channel" | "user"
    public String channelSlug = "";   // Letztes Pfadsegment
    public String channelCollId = ""; // "_c7958618" / "_uwydaw"
    public boolean followed;

    public final List<Stream> streams = new ArrayList<>();

    // ---------- Parser ----------

    /** media.search / media.details / subscription_feed / video.full-Items. */
    public static V fromMedia(JSONObject it) {
        V v = new V();
        v.fid = it.optLong("fid", it.optLong("id", 0));
        v.permalink = it.optString("permalink_id", "");
        v.title = it.optString("title", "");
        v.thumb = pickThumb(it);
        v.pageUrl = it.optString("url", "");
        if (v.pageUrl.isEmpty() && !v.permalink.isEmpty())
            v.pageUrl = "https://rumble.com/" + v.permalink;
        v.duration = it.optInt("duration", 0);
        v.views = it.optLong("views", 0);
        v.isShort = it.optBoolean("is_short", false);
        v.isLive = it.optBoolean("is_live", false) || it.optString("live_status").length() > 0;
        parseStreams(it.optJSONArray("videos"), v);
        parseBy(it.optJSONObject("by"), v);
        // Alternative: channel/user direkt am Item
        if (v.channelName.isEmpty()) {
            JSONObject c = it.optJSONObject("channel");
            if (c != null) parseBy(c, v);
        }
        v.followed = it.optBoolean("followed", false);
        return v;
    }

    /** video_collection.videos / video_collection.live Items (ohne streams/by). */
    public static V fromCollection(JSONObject it) {
        V v = new V();
        v.fid = it.optLong("id", it.optLong("fid", 0));
        v.permalink = it.optString("permalink_id", "");
        v.title = it.optString("title", "");
        v.thumb = it.optString("thumbnail", it.optString("thumb", ""));
        v.duration = it.optInt("duration", 0);
        v.views = it.optLong("views", 0);
        v.isShort = it.optBoolean("is_short", false);
        v.isLive = it.optBoolean("is_live", false);
        if (!v.permalink.isEmpty()) v.pageUrl = "https://rumble.com/" + v.permalink;
        return v;
    }

    /** Favoriten/Verlauf aus Store (nur summarisch). */
    public static V fromStore(JSONObject o) {
        V v = new V();
        v.fid = o.optLong("fid");
        v.title = o.optString("title");
        v.thumb = o.optString("thumb");
        v.pageUrl = o.optString("url");
        v.channelName = o.optString("channel");
        v.permalink = o.optString("permalink", "");
        return v;
    }

    private static String pickThumb(JSONObject it) {
        String t = it.optString("thumbnail", it.optString("thumb", ""));
        if (!t.isEmpty()) return t;
        JSONObject th = it.optJSONObject("thumbnails");
        if (th != null) {
            String v = th.optString("default", th.optString("medium", th.optString("small", "")));
            if (!v.isEmpty()) return v;
        }
        return "";
    }

    private static void parseStreams(JSONArray arr, V v) {
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject s = arr.optJSONObject(i);
            if (s == null) continue;
            Stream st = new Stream();
            st.url = s.optString("url", "");
            if (st.url.isEmpty()) continue;
            st.type = s.optString("type", "mp4");
            st.res = s.optInt("res", s.optInt("resolution", 0));
            st.kbps = s.optInt("bitrate_kbps", 0);
            st.quality = s.optString("quality_text", st.res > 0 ? st.res + "p" : "");
            // Dubletten vermeiden
            boolean dup = false;
            for (Stream x : v.streams) if (x.url.equals(st.url)) { dup = true; break; }
            if (!dup) v.streams.add(st);
        }
    }

    private static void parseBy(JSONObject by, V v) {
        if (by == null) return;
        v.channelName = by.optString("name", by.optString("title", ""));
        v.channelRelUrl = by.optString("relative_url", "");
        if (v.channelRelUrl.isEmpty()) v.channelRelUrl = by.optString("url", "");
        // url kann vollstaendig sein -> relativ machen
        if (v.channelRelUrl.startsWith("https://rumble.com"))
            v.channelRelUrl = v.channelRelUrl.substring("https://rumble.com".length());
        v.followed = by.optBoolean("followed", v.followed);
        String sid = by.optString("synthetic_id", "");
        if (!sid.isEmpty()) v.channelCollId = "_" + sid;
        if (v.channelCollId.isEmpty()) {
            String bid = by.optString("id", "");
            if (bid.startsWith("_")) v.channelCollId = bid;
        }
        String type = by.optString("type", "");
        if (v.channelRelUrl.contains("/c/")) v.channelType = "channel";
        else if (v.channelRelUrl.contains("/user/")) v.channelType = "user";
        else if (type.equals("channel") || type.equals("user")) v.channelType = type;
        // Slug = letztes Pfadsegment
        String path = v.channelRelUrl;
        int slash = path.lastIndexOf('/');
        if (slash >= 0 && slash < path.length() - 1) v.channelSlug = path.substring(slash + 1);
    }

    /** Zeit-String "1:23:45" oder Sekunden -> lesbar. */
    public static String fmtDuration(int sec) {
        if (sec <= 0) return "";
        int h = sec / 3600, m = (sec % 3600) / 60, s = sec % 60;
        if (h > 0) return String.format("%d:%02d:%02d", h, m, s);
        return String.format("%d:%02d", m, s);
    }

    public static String fmtViews(long n) {
        if (n >= 1_000_000) return String.format("%.1fM", n / 1_000_000.0);
        if (n >= 1_000) return String.format("%.1fK", n / 1_000.0);
        return String.valueOf(n);
    }
}
