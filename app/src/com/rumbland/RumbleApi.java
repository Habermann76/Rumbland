package com.rumbland;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.Map;

/**
 * Rumble service.php API-Client (aus com.rumble.battles dex + Kodi-Addon
 * reverse-engineered). KEIN Cloudflare noetig - service.php antwortet
 * direkt mit JSON. Session-Auth ueber Cookie u_s=<session>.
 */
public class RumbleApi {

    public static final String BASE = "https://rumble.com/service.php";
    private static final String UA = "Rumble/2.12.1 (Android)";

    public String session = "";   // u_s cookie value
    public String username = "";
    public static volatile String lastBlock = null; // gesetzt bei Geo-/Bot-Block
    public volatile String lastSetCookie = null;    // Set-Cookie-Header der letzten Response
    private final Map<String, String> cookies = new HashMap<>(); // Cookie-Jar (__cf_bm, u_s, a_s)

    /** Wird geworfen wenn Rumble den Request regional blockt. */
    public static class GeoBlockedException extends Exception {
        public GeoBlockedException(String m) { super(m); }
    }

    private static RumbleApi inst;
    public static synchronized RumbleApi get() {
        if (inst == null) inst = new RumbleApi();
        return inst;
    }

    public boolean loggedIn() { return session != null && session.length() > 0; }

    // ---------- low level ----------

    private JSONObject rawCall(String method, Map<String, String> params, boolean post) throws Exception {
        StringBuilder qs = new StringBuilder("name=").append(URLEncoder.encode(method, "UTF-8"));
        if (params != null) {
            for (Map.Entry<String, String> e : params.entrySet()) {
                if (e.getValue() == null) continue;
                qs.append('&').append(URLEncoder.encode(e.getKey(), "UTF-8"))
                  .append('=').append(URLEncoder.encode(e.getValue(), "UTF-8"));
            }
        }
        HttpURLConnection c = (HttpURLConnection) new URL(BASE + "?" + qs).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", UA);
        c.setRequestProperty("Accept", "application/json");
        c.setRequestProperty("Referer", "https://rumble.com/");
        if (!cookies.isEmpty()) {
            StringBuilder cb = new StringBuilder();
            for (Map.Entry<String, String> e : cookies.entrySet()) {
                if (cb.length() > 0) cb.append("; ");
                cb.append(e.getKey()).append('=').append(e.getValue());
            }
            c.setRequestProperty("Cookie", cb.toString());
        }
        byte[] body = null;
        if (post) {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            for (Map.Entry<String, String> e : params.entrySet()) {
                if (e.getKey().equals("name")) continue;
                if (bos.size() > 0) bos.write('&');
                bos.write((URLEncoder.encode(e.getKey(), "UTF-8") + "="
                        + URLEncoder.encode(e.getValue(), "UTF-8")).getBytes("UTF-8"));
            }
            body = bos.toByteArray();
        }
        int code = c.getResponseCode();
        // Set-Cookie einsammeln (kann mehrfach vorkommen: __cf_bm, u_s, a_s, ...)
        java.util.List<String> cookieList = c.getHeaderFields().get("Set-Cookie");
        lastSetCookie = cookieList == null ? null : android.text.TextUtils.join("; ", cookieList);
        if (cookieList != null) {
            for (String sc : cookieList) {
                int semi = sc.indexOf(';');
                String pair = semi > 0 ? sc.substring(0, semi) : sc;
                int eq = pair.indexOf('=');
                if (eq > 0) cookies.put(pair.substring(0, eq).trim(), pair.substring(eq + 1).trim());
            }
        }
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        String text = in == null ? "" : new String(readAll(in), "UTF-8");
        c.disconnect();
        // Geo-/Bot-Block erkennen (403/451, Cloudflare-Challenge, Access-Denied)
        String low = text == null ? "" : text.toLowerCase(java.util.Locale.ROOT);
        boolean block = code == 403 || code == 451
                || low.contains("cloudflare") && low.contains("challenge")
                || low.contains("access denied") || low.contains("geo-block")
                || low.contains("not available in your") || low.contains("region");
        if (block) {
            lastBlock = "HTTP " + code;
            throw new GeoBlockedException("HTTP " + code);
        }
        lastBlock = null;
        JSONObject root;
        try {
            root = new JSONObject(text);
        } catch (Exception je) {
            throw new Exception("HTTP " + code + " (kein JSON)");
        }
        JSONArray errs = root.optJSONArray("errors");
        if (errs != null && errs.length() > 0) {
            JSONObject e0 = errs.optJSONObject(0);
            String msg = e0 != null ? e0.optString("message", "API-Fehler") : "API-Fehler";
            throw new Exception(msg);
        }
        JSONObject data = root.optJSONObject("data");
        // success=false nur werfen wenn das Feld explizit vorhanden ist
        if (data != null && data.has("success") && !data.optBoolean("success")) {
            throw new Exception(data.optString("error", "API-Fehler"));
        }
        return data != null ? data : root;
    }

    /** GET-Call: liefert data-Objekt oder null. */
    public JSONObject call(String method, Map<String, String> params) throws Exception {
        return rawCall(method, params, false);
    }

    /** POST-Call (fuer user.* Aktionen). */
    public JSONObject post(String method, Map<String, String> params) throws Exception {
        Map<String, String> p = new HashMap<>(params);
        return rawCall(method, p, true);
    }

    private static Map<String, String> p(Object... kv) {
        Map<String, String> m = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(String.valueOf(kv[i]), String.valueOf(kv[i + 1]));
        return m;
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return bos.toByteArray();
    }

    // ---------- oeffentliche Endpunkte ----------

    public JSONArray searchVideos(String q, int offset, int limit) throws Exception {
        JSONObject d = call("media.search", p("query", q, "limit", limit, "offset", offset));
        return d == null ? new JSONArray() : d.optJSONArray("items");
    }

    // Details-Cache: mit warmDetails() vorgewaermte Videos starten sofort.
    private static final java.util.concurrent.ConcurrentHashMap<Long, JSONObject> DETAILS =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.concurrent.ExecutorService WARM =
            java.util.concurrent.Executors.newFixedThreadPool(2);

    /** Holt media.details im Hintergrund (für sichtbare Kacheln). */
    public static void warmDetails(final long fid) {
        if (fid <= 0 || DETAILS.containsKey(fid)) return;
        WARM.execute(new Runnable() {
            public void run() {
                try {
                    JSONObject d = get().videoDetails(fid);
                    if (d != null) DETAILS.put(fid, d);
                } catch (Exception ignored) {}
            }
        });
    }

    public JSONObject videoDetails(long fid) throws Exception {
        JSONObject hit = DETAILS.remove(fid);
        if (hit != null) return hit;
        JSONObject d = call("media.details", p("id", fid));
        // Neuere/videos nur als HLS: Default-API liefert data:null -> api=7
        JSONArray vids = d == null ? null : d.optJSONArray("videos");
        if (vids == null || vids.length() == 0) {
            JSONObject d7 = call("media.details", p("api", "7", "id", fid));
            JSONArray v7 = d7 == null ? null : d7.optJSONArray("videos");
            if (v7 != null && v7.length() > 0) return d7;
        }
        return d;
    }

    public JSONObject collectionVideos(String colId, int offset, int limit) throws Exception {
        return call("video_collection.videos", p("id", colId, "limit", limit, "offset", offset));
    }

    public JSONObject liveVideos(int offset, int limit) throws Exception {
        return call("video_collection.live", p("front", "live", "limit", limit, "offset", offset));
    }

    public JSONObject featured() throws Exception {
        return call("video_collection.featured", null);
    }

    public JSONObject pills() throws Exception {
        return call("video_collection.pills", null);
    }

    public JSONObject collectionSearch(String q) throws Exception {
        return call("video_collection.search", p("query", q));
    }

    public JSONObject shorts() throws Exception {
        return call("shorts.feed", null);
    }

    public JSONObject autocomplete(String q) throws Exception {
        return call("search.autocomplete", p("query", q));
    }

    public JSONObject categories() throws Exception {
        return call("category.list", null);
    }

    // ---------- Auth ----------

    /** Login: get_salts -> password_hashes -> 2fa.first_step -> user.login.
     *  Gibt Session zurueck. */
    public boolean login(String user, String pass) throws Exception {
        // WICHTIG: KEIN response_type-Param — mit ihm kommt 400/salts:false!
        // Rumble rate-limitet Auth-Calls hart -> bis zu 4 Versuche mit Pause.
        JSONObject saltsResp = null;
        JSONArray salts = null;
        for (int attempt = 0; attempt < 4; attempt++) {
            if (attempt > 0) {
        // __cf_bm muss geeint werden: Versuch 1 liefert 400, Versuch 2
        // mit dem Cookie aus Versuch 1 liefert Salts -> Jar BEHALTEN.
                try { Thread.sleep(1500 + attempt * 1500); } catch (InterruptedException ie) {}
            }
            try {
                saltsResp = post("user.get_salts", p("username", user));
            } catch (Exception e) {
                android.util.Log.w("Rumbland", "get_salts try" + attempt + " failed", e);
                saltsResp = null;
            }
            android.util.Log.i("Rumbland", "get_salts try" + attempt + " -> " + saltsResp);
            salts = saltsResp == null ? null : saltsResp.optJSONArray("salts");
            if (salts != null && salts.length() >= 3) break;
            salts = null;
        }
        if (salts == null || salts.length() < 3) {
            // salts kann boolean false sein (unbekannter Account)
            throw new Exception("Keine Salts erhalten"
                    + (saltsResp != null && saltsResp.has("salts") ? " (Account unbekannt?)" : ""));
        }
        String s0 = salts.optString(0), s1 = salts.optString(1), s2 = salts.optString(2);
        String hashes = RumbleHash.loginHashes(pass, s0, s1, s2);
        // 2FA-Vorabcheck (optional, Fehler nicht fatal — Endpoint evtl. tot)
        try {
            JSONObject fa = post("user.2fa.first_step",
                    p("legacy_password", "1", "login", user, "password", hashes,
                            "redirect_uri", "https://rumble.com"));
            if (fa != null && !fa.isNull("totp_id") && !fa.optString("totp_id", "").isEmpty()) {
                throw new Exception("2FA erforderlich - noch nicht unterstuetzt");
            }
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("2FA")) throw e;
            android.util.Log.w("Rumbland", "2fa.first_step fehlgeschlagen (ignoriert)", e);
        }
        JSONObject r = post("user.login", p("username", user, "password_hashes", hashes));
        if (r == null) throw new Exception("Login fehlgeschlagen");
        String sess = r.optString("session", "");
        if (sess.isEmpty()) sess = cookies.get("u_s"); // Session kommt als Cookie
        if (sess.isEmpty()) throw new Exception("Login fehlgeschlagen (kein Session-Token)");
        session = sess;
        username = user;
        Store.get().saveSession(sess, user);
        return true;
    }

    public void logout() {
        session = ""; username = "";
        cookies.clear();
        Store.get().clearSession();
    }

    public void restoreSession(String sess, String user) {
        session = sess == null ? "" : sess;
        username = user == null ? "" : user;
        if (!session.isEmpty()) cookies.put("u_s", session);
    }

    // ---------- TV-Pairing-Login (roku.link.code_get/code_verify) ----------

    /** Holt einen Pairing-Code; liefert data-Objekt (regCode, retryInterval, retryDuration). */
    public JSONObject pairingCodeGet(String deviceId) throws Exception {
        JSONObject r = post("roku.link.code_get", p("deviceID", deviceId));
        android.util.Log.i("Rumbland", "code_get(" + deviceId + ") -> " + r);
        if (r == null) throw new Exception("Kein Pairing-Code erhalten");
        return r;
    }

    /**
     * Prueft den Code. Rueckgabe: "incomplete" | "success" | "failure".
     * Bei "success" ist session/username bereits gesetzt und gespeichert.
     */
    public String pairingCodeVerify(String regCode) throws Exception {
        JSONObject r = post("roku.link.code_verify", p("regCode", regCode));
        android.util.Log.i("Rumbland", "code_verify -> " + r + " | cookie: " + lastSetCookie);
        // status/message koennen auf root-Ebene oder unter "data" stehen
        JSONObject d = r == null ? null : r.optJSONObject("data");
        if (d == null && r != null && r.has("status")) d = r;
        if (d == null) throw new Exception("Ungueltige Verify-Antwort");
        String status = d.optString("status", "");
        if (!"success".equalsIgnoreCase(status)) {
            if ("failure".equalsIgnoreCase(status) && d.has("message"))
                return "failure: " + d.optString("message");
            return status;
        }
        // Session-Cookie u_s (Cookie-Jar wurde in rawCall aktualisiert)
        String sess = cookies.get("u_s");
        if (sess == null || sess.isEmpty()) {
            String sc = lastSetCookie;
            if (sc != null) {
                for (String part : sc.split(";")) {
                    String t = part.trim();
                    if (t.startsWith("u_s=")) { sess = t.substring(4); break; }
                }
            }
        }
        JSONObject user = d.optJSONObject("user");
        String uname = user == null ? "" : user.optString("userName", user.optString("username", ""));
        if (sess == null || sess.isEmpty()) {
            // Fallback: user-Objekt ohne Cookie -> Session evtl. im Body
            sess = d.optString("session", "");
        }
        if (sess == null || sess.isEmpty()) throw new Exception("Kein Session-Token in Antwort");
        android.util.Log.i("Rumbland", "pairing success user=" + uname + " sess=" + sess);
        session = sess;
        username = uname;
        Store.get().saveSession(sess, uname);
        return "success";
    }

    // ---------- Account-Aktionen (Session noetig) ----------

    /** subscribe/unsubscribe: type = 'channel' oder 'user', slug = Name. */
    public boolean subscribe(String type, String slug, boolean add) throws Exception {
        // api=2 noetig (Kodi-Addon); Params gehen als Form-Body
        Map<String, String> params = new HashMap<>();
        params.put("api", "2");
        params.put("slug", slug);
        params.put("type", type);
        params.put("action", add ? "subscribe" : "unsubscribe");
        JSONObject r = rawCall("user.subscribe", params, true);
        return r != null;
    }

    public JSONArray subscriptionFeed(int page, int limit) throws Exception {
        JSONObject d = call("user.subscription_feed",
                p("api", "7", "limit", limit, "offset", (page - 1) * limit, "options", "video.full"));
        return d == null ? new JSONArray() : d.optJSONArray("items");
    }

    public JSONArray followingList() throws Exception {
        JSONObject d = call("user.following_list", null);
        if (d == null) return new JSONArray();
        JSONArray items = d.optJSONArray("items");
        if (items != null) return items;
        return d.optJSONArray("channels") != null ? d.optJSONArray("channels") : new JSONArray();
    }

    public JSONArray watchLater(int offset, int limit) throws Exception {
        JSONObject d = call("playlist.get", p("playlist_id", "watch-later", "limit", limit, "offset", offset));
        if (d == null) return new JSONArray();
        JSONArray items = d.optJSONArray("items");
        if (items != null) return items;
        JSONArray vids = d.optJSONArray("videos");
        return vids != null ? vids : new JSONArray();
    }

    public boolean playlistAdd(long fid) throws Exception {
        post("playlist.add_video", p("playlist_id", "watch-later", "video_id", fid));
        return true;
    }

    public boolean playlistRemove(long fid) throws Exception {
        post("playlist.delete_video", p("playlist_id", "watch-later", "video_id", fid));
        return true;
    }
}
