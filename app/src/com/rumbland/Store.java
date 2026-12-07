package com.rumbland;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** SharedPreferences-Store: Session, Favoriten, Verlauf, Einstellungen. */
public class Store {

    private static Store inst;
    private static Context appCtx;
    private final SharedPreferences sp;

    private Store(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("rumbland", Context.MODE_PRIVATE);
    }

    /** Einmalig pro Prozess aufrufen (z.B. in MainActivity.onCreate). */
    public static synchronized void init(Context c) {
        appCtx = c.getApplicationContext();
        if (inst == null) inst = new Store(appCtx);
    }

    /** Variante ohne Context - braucht init() oder get(ctx) vorher. */
    public static Store get() {
        if (inst == null && appCtx != null) inst = new Store(appCtx);
        if (inst == null) throw new IllegalStateException("Store nicht initialisiert");
        return inst;
    }

    public static synchronized Store get(Context c) {
        init(c);
        return inst;
    }

    // Session
    public void saveSession(String sess, String user) {
        sp.edit().putString("session", sess).putString("username", user).apply();
    }
    public void clearSession() { sp.edit().remove("session").remove("username").apply(); }
    public String session() { return sp.getString("session", ""); }
    public String username() { return sp.getString("username", ""); }

    // Favoriten: JSONArray von {fid,title,thumb,url}
    public synchronized List<JSONObject> favorites() {
        List<JSONObject> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString("favorites", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getJSONObject(i));
        } catch (Exception ignored) {}
        return out;
    }

    public synchronized boolean isFav(long fid) {
        for (JSONObject o : favorites()) if (o.optLong("fid") == fid) return true;
        return false;
    }

    public synchronized void toggleFav(V v) {
        List<JSONObject> list = favorites();
        boolean removed = false;
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).optLong("fid") == v.fid) { list.remove(i); removed = true; }
        }
        if (!removed) {
            try {
                JSONObject o = new JSONObject();
                o.put("fid", v.fid);
                o.put("title", v.title);
                o.put("thumb", v.thumb);
                o.put("url", v.pageUrl);
                o.put("channel", v.channelName);
                o.put("permalink", v.permalink);
                list.add(0, o);
            } catch (Exception ignored) {}
        }
        try {
            JSONArray a = new JSONArray();
            for (JSONObject o : list) a.put(o);
            sp.edit().putString("favorites", a.toString()).apply();
        } catch (Exception ignored) {}
    }

    // Letzte Suchen
    public synchronized void addRecentSearch(String q) {
        List<String> list = recentSearches();
        list.remove(q);
        list.add(0, q);
        while (list.size() > 12) list.remove(list.size() - 1);
        try {
            JSONArray a = new JSONArray();
            for (String s : list) a.put(s);
            sp.edit().putString("recent", a.toString()).apply();
        } catch (Exception ignored) {}
    }

    public synchronized List<String> recentSearches() {
        List<String> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString("recent", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        } catch (Exception ignored) {}
        return out;
    }

    // Playback-Qualitaet: "ask" (Dialog), "auto" (adaptive) oder "1080"/"720"/"480"/"360"
    public String quality() { return sp.getString("quality", "ask"); }
    public void setQuality(String q) { sp.edit().putString("quality", q).apply(); }

    // Mehr Puffern bei schlechter Leitung/VPN
    public boolean bufferMore() { return sp.getBoolean("buffer_more", false); }
    public void setBufferMore(boolean on) { sp.edit().putBoolean("buffer_more", on).apply(); }

    // Video-Seitenverhaeltnis anpassen (Shorts/Hochformat ohne Stretch)
    public boolean videoFit() { return sp.getBoolean("video_fit", true); }
    public void setVideoFit(boolean on) { sp.edit().putBoolean("video_fit", on).apply(); }

    // Persistente Geraete-ID (Pairing-deviceID-Fallback)
    public String deviceId() { return sp.getString("device_id", ""); }
    public void setDeviceId(String id) { sp.edit().putString("device_id", id).apply(); }
}
