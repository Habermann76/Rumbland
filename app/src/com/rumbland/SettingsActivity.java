package com.rumbland;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

/** Einstellungen: einspaltige Aktions-Liste (ADHD-tauglich,
 *  eine Zeile = eine Aktion, Status als Unterzeile). */
public class SettingsActivity extends Activity {

    private static final int REQ_VPN = 42;
    private static final int REQ_OVPN = 43;

    private static class Item {
        String title, sub;
        int action; // ACTION_*
        String arg; // z.B. Profil-UUID
        boolean enabled = true;
        boolean dot;  // gruener Punkt = aktive Verbindung
    }

    private static final int A_PROXY = 1, A_ROTATE = 2, A_MODE = 3, A_COUNTRY = 4,
            A_OVPN_API = 5, A_OVPN_PROFILE = 6, A_OPAL_STATUS = 7,
            A_OPAL_PASS = 8, A_OPAL_HOST = 9, A_INFO = 10, A_OPAL_PICK = 11,
            A_OVPN_PICK = 12, A_PROXY_PICK = 13, A_PROXY_CUSTOM = 14,
            A_BUFFER = 15, A_VFIT = 16, A_QUALITY = 17, A_UPDATE = 18;

    private final List<Item> items = new ArrayList<>();
    private ListView list;
    private int selPos = -1;
    private OvpnManager ovpn;
    private static boolean opalUp;          // letzter bekannter Opal-Status
    private static String opalActive = "";  // Name des aktiven Exits
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        public void run() { rebuild(); ui.postDelayed(this, 2500); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Store.init(this);

        list = new ListView(this);
        list.setBackgroundColor(Brand.BG);
        list.setDivider(null);
        list.setDividerHeight(10);
        list.setSelector(android.R.color.transparent);
        list.setPadding(40, 20, 40, 20);
        list.setClipToPadding(false);
        setContentView(list);

        list.setAdapter(new ItemAdapter());
        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            public void onItemClick(android.widget.AdapterView<?> p, View v, int pos, long id) {
                Item it = items.get(pos);
                if (!it.enabled) return;
                act(it);
            }
        });
        list.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                selPos = pos;
                if (list.getAdapter() != null) ((BaseAdapter) list.getAdapter()).notifyDataSetChanged();
            }
            public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });

        ovpn = new OvpnManager(this, new OvpnManager.Listener() {
            public void onState(String state, String message) { ui.post(new Runnable() { public void run() { rebuild(); }}); }
            public void onProfiles(List<de.blinkt.openvpn.api.APIVpnProfile> ps) { ui.post(new Runnable() { public void run() { rebuild(); }}); }
            public void onError(String msg) { ui.post(new Runnable() { public void run() {
                Toast.makeText(SettingsActivity.this, Lang.t(SettingsActivity.this, "set.ovpn.err") + msg, Toast.LENGTH_LONG).show();
            }}); }
        });
        ovpn.bind();
        rebuild();
        ui.post(ticker);
    }

    // ---------- Liste ----------

    private void rebuild() {
        items.clear();
        ProxyManager pm = ProxyManager.get(this);
        pm.ensureLoaded();

        // --- Proxy ---
        Item proxy = new Item();
        proxy.action = A_PROXY;
        proxy.title = ProxyVpnService.tunnelActive ? Lang.t(this, "set.proxy.on") : Lang.t(this, "set.proxy.off");
        proxy.sub = pm.getStatus();
        items.add(proxy);

        Item rot = new Item();
        rot.action = A_ROTATE; rot.title = Lang.t(this, "set.rotate");
        rot.sub = Lang.t(this, "set.rotate.sub");
        items.add(rot);

        Item pp = new Item();
        pp.action = A_PROXY_PICK; pp.title = Lang.t(this, "set.proxy.pick");
        ProxyManager.Proxy act = pm.getActive();
        pp.sub = act != null ? act.label()
                + (act.manual ? " " + Lang.t(this, "set.proxy.eigen") : "")
                : Lang.t(this, "set.proxy.picksub");
        items.add(pp);

        Item pc = new Item();
        pc.action = A_PROXY_CUSTOM; pc.title = Lang.t(this, "set.proxy.custom");
        pc.sub = !pm.getCustomProxiesText().trim().isEmpty()
                ? Lang.t(this, "set.proxy.custom.y")
                : Lang.t(this, "set.proxy.custom.n");
        items.add(pc);

        // --- Auto ---
        Item mode = new Item();
        mode.action = A_MODE;
        mode.title = Lang.t(this, "set.mode") + AutoGeo.modeLabel(AutoGeo.getMode(this));
        mode.sub = Lang.t(this, "set.mode.sub");
        items.add(mode);

        Item land = new Item();
        land.action = A_COUNTRY;
        land.title = Lang.t(this, "set.country") + AutoGeo.countryLabel(AutoGeo.getCountry(this));
        land.sub = Lang.t(this, "set.country.sub");
        items.add(land);

        Item buf = new Item();
        buf.action = A_BUFFER;
        boolean bm = Store.get(this).bufferMore();
        buf.title = Lang.t(this, "set.buffer")
                + (bm ? Lang.t(this, "set.buffer.on") : Lang.t(this, "set.buffer.off"));
        buf.dot = bm;
        buf.sub = Lang.t(this, "set.buffer.sub");
        items.add(buf);

        Item vf = new Item();
        vf.action = A_VFIT;
        boolean fit = Store.get(this).videoFit();
        vf.title = Lang.t(this, "set.vfit")
                + (fit ? Lang.t(this, "set.vfit.on") : Lang.t(this, "set.vfit.off"));
        vf.dot = fit;
        vf.sub = Lang.t(this, "set.vfit.sub");
        items.add(vf);

        Item qa = new Item();
        qa.action = A_QUALITY;
        String q = Store.get(this).quality();
        qa.title = Lang.t(this, "set.quality") + qualityLabel(q);
        qa.sub = Lang.t(this, "set.quality.sub");
        items.add(qa);

        // --- OVPN ---
        Item api = new Item();
        api.action = A_OVPN_API;
        api.title = Lang.t(this, "set.ovpn.api");
        api.sub = ovpn != null && ovpn.isPermitted() ? Lang.t(this, "set.ovpn.api.y") : Lang.t(this, "set.ovpn.api.n");
        items.add(api);

        List<de.blinkt.openvpn.api.APIVpnProfile> ps =
                ovpn != null ? ovpn.getProfiles() : null;
        if (ps != null && !ps.isEmpty()) {
            String activeName = "";
            for (de.blinkt.openvpn.api.APIVpnProfile p : ps) {
                if (ovpn.isProfileConnected(p.mUUID)) {
                    activeName = p.mName == null || p.mName.isEmpty() ? "Profil" : p.mName;
                    break;
                }
            }
            Item pk = new Item();
            pk.action = A_OVPN_PICK;
            pk.title = Lang.t(this, "set.ovpn.pick");
            pk.dot = ovpn.isConnected() && !activeName.isEmpty();
            pk.sub = pk.dot ? Lang.t(this, "set.ovpn.conn") + activeName
                    : Lang.t(this, "set.ovpn.picksub");
            items.add(pk);
        } else {
            Item none = new Item();
            none.action = A_INFO; none.enabled = false;
            none.title = ovpn != null && ovpn.isInstalled() ? Lang.t(this, "set.ovpn.none") : Lang.t(this, "set.ovpn.noapp");
            items.add(none);
        }

        // --- Opal ---
        Item os = new Item();
        os.action = A_OPAL_STATUS;
        os.title = Lang.t(this, "set.opal.status");
        os.sub = OpalManager.isConfigured(this)
                ? OpalManager.getHost(this) : Lang.t(this, "set.opal.needpw");
        items.add(os);

        Item opk = new Item();
        opk.action = A_OPAL_PICK; opk.title = Lang.t(this, "set.opal.pick");
        opk.dot = opalUp;
        opk.sub = opalUp ? Lang.t(this, "set.ovpn.conn") + opalActive : Lang.t(this, "set.opal.picksub");
        items.add(opk);

        Item op = new Item();
        op.action = A_OPAL_PASS; op.title = Lang.t(this, "set.opal.pass");
        items.add(op);

        Item oh = new Item();
        oh.action = A_OPAL_HOST; oh.title = Lang.t(this, "set.opal.host");
        oh.sub = OpalManager.getHost(this);
        items.add(oh);

        Item oi = new Item();
        oi.action = A_INFO; oi.arg = "opal";
        oi.title = "Was ist Opal? (GL.iNet)";
        oi.sub = "Funktioniert mit allen GL.iNet-Routern";
        items.add(oi);

        Item vi = new Item();
        vi.action = A_INFO; vi.arg = "vpn";
        vi.title = "VPN-Tipp: kostenlose TCP-VPNs";
        vi.sub = "Welche Free-VPNs sich lohnen";
        items.add(vi);

        Item li = new Item();
        li.action = A_INFO; li.arg = "lang";
        li.title = Lang.t(this, "lang.settings") + Lang.label(this);
        items.add(li);

        Item upd = new Item();
        upd.action = A_UPDATE;
        upd.title = Lang.t(this, "set.update");
        upd.sub = Lang.t(this, "set.update.sub");
        items.add(upd);

        Item info = new Item();
        info.action = A_INFO; info.enabled = false;
        info.title = "Rumbland " + appVersion();
        info.sub = Lang.t(this, "set.info");
        items.add(info);

        if (list.getAdapter() != null) ((BaseAdapter) list.getAdapter()).notifyDataSetChanged();
        else list.setAdapter(new ItemAdapter());
    }

    private String appVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) { return "?"; }
    }

    // ---------- Aktionen ----------

    private void act(Item it) {
        switch (it.action) {
            case A_PROXY: toggleProxyTunnel(); break;
            case A_ROTATE:
                ProxyManager.get(this).rotate();
                Toast.makeText(this, Lang.t(this, "set.newproxy"), Toast.LENGTH_SHORT).show();
                break;
            case A_MODE: cycleMode(); break;
            case A_COUNTRY: cycleCountry(); break;
            case A_BUFFER:
                Store.get(this).setBufferMore(!Store.get(this).bufferMore());
                rebuild();
                break;
            case A_VFIT:
                Store.get(this).setVideoFit(!Store.get(this).videoFit());
                rebuild();
                break;
            case A_QUALITY: pickQuality(); break;
            case A_UPDATE: checkUpdate(SettingsActivity.this, false); break;
            case A_OVPN_API:
                if (ovpn != null) ovpn.requestApiAccess();
                break;
            case A_OVPN_PROFILE:
                if (!ovpn.isPermitted()) { ovpn.requestApiAccess(); return; }
                if (ovpn.isConnected()) ovpn.disconnect();
                else ovpn.startProfile(it.arg);
                break;
            case A_OPAL_STATUS: opalStatus(); break;
            case A_OPAL_PICK: opalPick(); break;
            case A_OVPN_PICK: ovpnPick(); break;
            case A_PROXY_PICK: pickProxy(); break;
            case A_PROXY_CUSTOM: editCustomProxies(); break;
            case A_OPAL_PASS: opalPassword(); break;
            case A_OPAL_HOST: opalHost(); break;
            case A_INFO:
                if ("lang".equals(it.arg)) Lang.pick(SettingsActivity.this, null);
                else showInfo(it.arg);
                break;
        }
    }

    // ---------- Update ----------

    static void checkUpdate(final android.app.Activity act, boolean auto) {
        final String cur = UpdateChecker.versionName(act);
        final android.app.ProgressDialog pd = new android.app.ProgressDialog(act);
        pd.setMessage(Lang.t(act, "upd.checking"));
        pd.setCancelable(false);
        pd.show();
        UpdateChecker.checkLatest(act, new UpdateChecker.Result() {
            public void onResult(final String latest, final String url) {
                act.runOnUiThread(new Runnable() { public void run() {
                    pd.dismiss();
                    if (latest == null) {
                        if (!auto) Toast.makeText(act, Lang.t(act, "upd.fail"), Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (!UpdateChecker.isNewer(latest, cur)) {
                        if (!auto) new android.app.AlertDialog.Builder(act)
                                .setTitle(Lang.t(act, "upd.title"))
                                .setMessage(cur + " = " + Lang.t(act, "upd.none") + " (" + latest + ")")
                                .setPositiveButton(Lang.t(act, "common.ok"), null).show();
                        return;
                    }
                    new android.app.AlertDialog.Builder(act)
                            .setTitle(Lang.t(act, "upd.title"))
                            .setMessage(cur + " -> " + latest)
                            .setPositiveButton(Lang.t(act, "upd.install"), new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int w) { downloadAndInstall(act, url); }
                            })
                            .setNegativeButton(Lang.t(act, "common.cancel"), null).show();
                }});
            }
        });
    }

    private static void downloadAndInstall(final android.app.Activity act, final String url) {
        final android.app.ProgressDialog pd = new android.app.ProgressDialog(act);
        pd.setMessage(Lang.t(act, "upd.dl"));
        pd.setProgressStyle(android.app.ProgressDialog.STYLE_HORIZONTAL);
        pd.setMax(100);
        pd.setCancelable(false);
        pd.show();
        new Thread(new Runnable() { public void run() {
            final boolean ok = UpdateChecker.download(act, url, new UpdateChecker.Progress() {
                public void onProgress(final long done, final long total) {
                    act.runOnUiThread(new Runnable() { public void run() {
                        if (total > 0) { pd.setProgress((int) (done * 100 / total)); }
                    }});
                }
            });
            act.runOnUiThread(new Runnable() { public void run() {
                pd.dismiss();
                if (ok) UpdateChecker.install(act);
                else Toast.makeText(act, Lang.t(act, "upd.fail"), Toast.LENGTH_LONG).show();
            }});
        }}).start();
    }

    private void showInfo(String topic) {
        String title, msg;
        if ("opal".equals(topic)) {
            title = Lang.t(this, "info.opal.title");
            msg = Lang.t(this, "info.opal.msg");
        } else {
            title = Lang.t(this, "info.vpn.title");
            msg = Lang.t(this, "info.vpn.msg");
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle(title).setMessage(msg)
                .setPositiveButton(Lang.t(this, "common.ok"), null).show();
    }

    private void toggleProxyTunnel() {
        if (ProxyVpnService.tunnelActive) {
            Intent i = new Intent(this, ProxyVpnService.class);
            i.setAction(ProxyVpnService.ACTION_STOP);
            startService(i);
            return;
        }
        Intent prepare = VpnService.prepare(this);
        if (prepare != null) startActivityForResult(prepare, REQ_VPN);
        else startProxyService();
    }

    private void startProxyService() {
        Intent i = new Intent(this, ProxyVpnService.class);
        i.setAction(ProxyVpnService.ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
        else startService(i);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_VPN && res == RESULT_OK) startProxyService();
        if (req == REQ_OVPN || req == OvpnManager.REQ_API) ovpn.onPermissionResult();
    }

    private void cycleMode() {
        String[] modes = {AutoGeo.MODE_OFF, AutoGeo.MODE_PROXY, AutoGeo.MODE_VPN, AutoGeo.MODE_OPAL};
        String cur = AutoGeo.getMode(this);
        int idx = 0;
        for (int i = 0; i < modes.length; i++) if (modes[i].equals(cur)) idx = i;
        AutoGeo.setMode(this, modes[(idx + 1) % modes.length]);
    }

    private void cycleCountry() {
        String[] keys = AutoGeo.countryKeys();
        String[] labels = AutoGeo.countryLabels();
        String cur = AutoGeo.getCountry(this);
        int idx = 0;
        for (int i = 0; i < keys.length; i++) if (keys[i].equals(cur)) idx = i;
        AutoGeo.setCountry(this, keys[(idx + 1) % keys.length]);
    }

    // ---------- Videoqualitaet ----------

    private static final String[] Q_KEYS = {"ask", "auto", "1080", "720", "480", "360"};

    private String qualityLabel(String q) {
        if ("ask".equals(q)) return Lang.t(this, "set.q.ask");
        if ("auto".equals(q)) return Lang.t(this, "set.q.auto");
        return q + "p";
    }

    /** Dropdown: ask = Dialog bei jedem Video, auto/fest = ohne Nachfrage. */
    private void pickQuality() {
        String[] labels = new String[Q_KEYS.length];
        for (int i = 0; i < Q_KEYS.length; i++) labels[i] = qualityLabel(Q_KEYS[i]);
        String cur = Store.get(this).quality();
        int sel = 0;
        for (int i = 0; i < Q_KEYS.length; i++) if (Q_KEYS[i].equals(cur)) sel = i;
        new android.app.AlertDialog.Builder(this)
                .setTitle(Lang.t(this, "set.quality"))
                .setSingleChoiceItems(labels, sel, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int which) {
                        Store.get(SettingsActivity.this).setQuality(Q_KEYS[which]);
                        d.dismiss();
                        rebuild();
                    }
                })
                .setNegativeButton(Lang.t(this, "common.cancel"), null)
                .show();
    }

    // ---------- Proxy-Auswahl ----------

    /** Dropdown: eigene (paid) zuerst, dann getestete Free-Proxies. */
    private void pickProxy() {
        ProxyManager pm = ProxyManager.get(this);
        pm.ensureLoaded();
        List<ProxyManager.Proxy> all = new ArrayList<>();
        java.util.Set<String> seen = new java.util.LinkedHashSet<>();
        for (ProxyManager.Proxy p : pm.getManual())
            if (seen.add(p.key())) all.add(p);
        List<ProxyManager.Proxy> work = new ArrayList<>(pm.getWorking());
        java.util.Collections.sort(work, new java.util.Comparator<ProxyManager.Proxy>() {
            public int compare(ProxyManager.Proxy a, ProxyManager.Proxy b) {
                return Long.compare(a.ms <= 0 ? Long.MAX_VALUE : a.ms,
                                    b.ms <= 0 ? Long.MAX_VALUE : b.ms);
            }
        });
        for (ProxyManager.Proxy p : work)
            if (seen.add(p.key())) all.add(p);
        final ProxyManager.Proxy act = pm.getActive();
        if (all.isEmpty()) {
            Toast.makeText(this, Lang.t(this, "set.proxy.none"), Toast.LENGTH_SHORT).show();
            pm.refreshAsync();
            return;
        }
        final int cap = Math.min(all.size(), 60);
        final List<ProxyManager.Proxy> shown = all.subList(0, cap);
        String[] names = new String[cap + 2];
        for (int i = 0; i < cap; i++) {
            ProxyManager.Proxy p = shown.get(i);
            boolean isAct = act != null && act.key().equals(p.key());
            names[i] = (isAct ? "\u25CF " : "   ") + p.label()
                    + (p.manual ? " " + Lang.t(this, "set.proxy.eigen")
                                : " (" + p.ms + "ms)")
                    + (isAct ? " (" + Lang.t(this, "set.ovpn.activ") + ")" : "");
        }
        names[cap] = Lang.t(this, "set.proxy.reload");
        names[cap + 1] = Lang.t(this, "common.cancel");
        new android.app.AlertDialog.Builder(this)
                .setTitle(Lang.t(this, "set.proxy.pick.title")
                        + " (" + pm.getWorking().size() + ")")
                .setItems(names, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        if (w < cap) {
                            pm.setActive(shown.get(w));
                            Toast.makeText(SettingsActivity.this,
                                    shown.get(w).label(), Toast.LENGTH_SHORT).show();
                            rebuild();
                        } else if (w == cap) {
                            pm.refreshAsync();
                            Toast.makeText(SettingsActivity.this,
                                    Lang.t(SettingsActivity.this, "set.proxy.reloading"),
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .show();
    }

    /** eigene/paid Proxies zeilenweise eintragen (mit Auth). */
    private void editCustomProxies() {
        final ProxyManager pm = ProxyManager.get(this);
        final android.widget.EditText et = new android.widget.EditText(this);
        et.setText(pm.getCustomProxiesText());
        et.setHint(Lang.t(this, "set.proxy.custom.hint"));
        et.setMinLines(4);
        et.setGravity(Gravity.TOP | Gravity.START);
        et.setTextColor(Color.WHITE);
        et.setHintTextColor(Color.GRAY);
        int pad = (int) (12 * getResources().getDisplayMetrics().density);
        et.setPadding(pad, pad, pad, pad);
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(et);
        new android.app.AlertDialog.Builder(this)
                .setTitle(Lang.t(this, "set.proxy.custom.title"))
                .setMessage(Lang.t(this, "set.proxy.custom.msg"))
                .setView(sv)
                .setPositiveButton(Lang.t(this, "common.save"),
                        new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        pm.setCustomProxiesText(et.getText().toString());
                        Toast.makeText(SettingsActivity.this,
                                Lang.t(SettingsActivity.this, "set.proxy.custom.saved"),
                                Toast.LENGTH_SHORT).show();
                        rebuild();
                    }
                })
                .setNegativeButton(Lang.t(this, "common.cancel"), null)
                .show();
    }

    // ---------- Opal ----------

    private void opalPassword() {
        final android.widget.EditText et = new android.widget.EditText(this);
        et.setHint(Lang.t(this, "set.opal.pw.hint"));
        et.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new android.app.AlertDialog.Builder(this)
                .setTitle(Lang.t(this, "set.opal.pw.title"))
                .setView(et)
                .setPositiveButton(Lang.t(this, "common.save"), new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        OpalManager.setPassword(SettingsActivity.this, et.getText().toString().trim());
                        Toast.makeText(SettingsActivity.this, Lang.t(SettingsActivity.this, "set.opal.pw.saved"), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(Lang.t(this, "common.cancel"), null)
                .show();
    }

    private void opalHost() {
        final android.widget.EditText et = new android.widget.EditText(this);
        et.setText(OpalManager.getHost(this));
        new android.app.AlertDialog.Builder(this)
                .setTitle(Lang.t(this, "set.opal.host.title"))
                .setView(et)
                .setPositiveButton(Lang.t(this, "common.save"), new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        OpalManager.setHost(SettingsActivity.this, et.getText().toString().trim());
                    }
                })
                .setNegativeButton(Lang.t(this, "common.cancel"), null)
                .show();
    }

    private void opalStatus() {
        if (!OpalManager.isConfigured(this)) {
            Toast.makeText(this, Lang.t(this, "set.opal.needpw2"), Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, Lang.t(this, "set.opal.status2"), Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            public void run() {
                OpalManager op = new OpalManager(SettingsActivity.this);
                try {
                    org.json.JSONArray st = op.vpnStatus();
                    StringBuilder sb = new StringBuilder();
                    boolean up = false;
                    for (int i = 0; i < st.length(); i++) {
                        org.json.JSONObject t = st.optJSONObject(i);
                        if (t == null) continue;
                        boolean on = t.optInt("status") == 1;
                        if (on) { up = true; opalActive = t.optString("peer_name"); }
                        sb.append(t.optString("name")).append(": ")
                                .append(t.optString("peer_name"))
                                .append(" (").append(on ? Lang.t(SettingsActivity.this, "set.opal.on") : Lang.t(SettingsActivity.this, "set.opal.off")).append(")\n");
                    }
                    opalUp = up;
                    ui.post(new Runnable() { public void run() { rebuild(); }});
                    final String r = sb.length() == 0 ? Lang.t(SettingsActivity.this, "set.opal.tunnels") : sb.toString().trim();
                    ui.post(new Runnable() { public void run() {
                        new android.app.AlertDialog.Builder(SettingsActivity.this)
                                .setTitle(Lang.t(SettingsActivity.this, "set.opal.status.title"))
                                .setMessage(r)
                                .setPositiveButton(Lang.t(SettingsActivity.this, "common.ok"), null)
                                .show();
                    }});
                } catch (Exception e) {
                    final String m = e.getMessage() != null ? e.getMessage() : Lang.t(SettingsActivity.this, "common.unknown");
                    ui.post(new Runnable() { public void run() {
                        Toast.makeText(SettingsActivity.this, Lang.t(SettingsActivity.this, "set.opal.fail") + m, Toast.LENGTH_LONG).show();
                    }});
                } finally {
                    op.restoreTunnel();
                }
            }
        }, "opal-status").start();
    }

    /** Opal: Tunnel holen, Exit-Kandidaten auflisten, Auswahl anwenden. */
    private void opalPick() {
        if (!OpalManager.isConfigured(this)) {
            Toast.makeText(this, Lang.t(this, "set.opal.needpw"), Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, Lang.t(this, "set.opal.status2"), Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            public void run() {
                final OpalManager op = new OpalManager(SettingsActivity.this);
                final int[] tidBox = {-1};
                final int[] viaBox = {-1, -1};   // aktuelles via: group_id, client_id
                final List<OpalManager.ExitCandidate> cands = new ArrayList<>();
                try {
                    JSONArray tunnels = op.tunnels();
                    JSONObject tun = null;
                    for (int i = 0; i < tunnels.length(); i++) {
                        JSONObject t = tunnels.optJSONObject(i);
                        if (t == null) continue;
                        if (tun == null || t.optBoolean("enabled")) tun = t;
                        if (t.optBoolean("enabled")) break;
                    }
                    if (tun == null) throw new Exception(Lang.t(SettingsActivity.this, "set.opal.nowifi"));
                    tidBox[0] = tun.optInt("tunnel_id", -1);
                    JSONObject via = tun.optJSONObject("via");
                    if (via != null && "openvpn".equals(via.optString("type", ""))) {
                        viaBox[0] = via.optInt("group_id", -1);
                        viaBox[1] = via.optInt("client_id", -1);
                    }
                    cands.addAll(op.collectCandidates(AutoGeo.getCountry(SettingsActivity.this),
                            tidBox[0]));
                } catch (Exception e) {
                    final String m = e.getMessage() != null ? e.getMessage() : Lang.t(SettingsActivity.this, "common.unknown");
                    ui.post(new Runnable() { public void run() {
                        Toast.makeText(SettingsActivity.this, Lang.t(SettingsActivity.this, "set.opal.fail") + m, Toast.LENGTH_LONG).show();
                    }});
                    return;
                }
                if (cands.isEmpty()) {
                    ui.post(new Runnable() { public void run() {
                        Toast.makeText(SettingsActivity.this, Lang.t(SettingsActivity.this, "set.opal.noexit"),
                                Toast.LENGTH_LONG).show();
                    }});
                    return;
                }
                ui.post(new Runnable() { public void run() {
                    final int tid = tidBox[0];
                    final int vg = viaBox[0], vc = viaBox[1];
                    String[] names = new String[cands.size()];
                    for (int i = 0; i < cands.size(); i++) {
                        OpalManager.ExitCandidate cc = cands.get(i);
                        boolean active = cc.groupId == vg && cc.clientId == vc;
                        names[i] = (active ? "\u25CF " : "") + cc.label()
                                + (active ? " (" + Lang.t(SettingsActivity.this, "set.ovpn.activ") + ")" : "");
                    }
                    new android.app.AlertDialog.Builder(SettingsActivity.this)
                            .setTitle(Lang.t(SettingsActivity.this, "set.opal.pick.title"))
                            .setItems(names, new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int w) {
                                    applyOpalCandidate(op, cands.get(w));
                                }
                            })
                            .setNeutralButton(Lang.t(SettingsActivity.this, "set.opal.off"), new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int w) {
                                    opalTunnelOff(op, tid);
                                }
                            })
                            .setNegativeButton(Lang.t(SettingsActivity.this, "common.cancel"), null)
                            .show();
                }});
            }
        }, "opal-pick").start();
    }

    /** Gewaehlten Opal-Exit setzen + Tunnel toggeln + Status pruefen. */
    private void applyOpalCandidate(final OpalManager op, final OpalManager.ExitCandidate c) {
        Toast.makeText(this, Lang.t(this, "set.opal.conn") + c.name + " ...", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            public void run() {
                boolean ok = false;
                try {
                    op.setTunnelViaOpenVpn(c.tunnelId, c.groupId, c.clientId);
                    op.setTunnelEnabled(c.tunnelId, false);
                    Thread.sleep(2500);
                    op.setTunnelEnabled(c.tunnelId, true);
                    long deadline = System.currentTimeMillis() + 35000;
                    while (System.currentTimeMillis() < deadline) {
                        JSONArray st = op.vpnStatus();
                        for (int i = 0; i < st.length(); i++) {
                            JSONObject t = st.optJSONObject(i);
                            if (t != null && t.optInt("tunnel_id", -1) == c.tunnelId
                                    && t.optInt("status", 0) == 1) { ok = true; break; }
                        }
                        if (ok) break;
                        Thread.sleep(1500);
                    }
                } catch (Exception e) { /* ok bleibt false */ }
                final boolean up = ok;
                if (up) { opalUp = true; opalActive = c.name; }
                ui.post(new Runnable() { public void run() {
                    Toast.makeText(SettingsActivity.this,
                            up ? Lang.t(SettingsActivity.this, "set.opal.conn2") + c.name
                                    : Lang.t(SettingsActivity.this, "set.opal.fail") + c.name + " (" + Lang.t(SettingsActivity.this, "common.unknown") + ")",
                            Toast.LENGTH_LONG).show();
                    rebuild();
                }});
                op.restoreTunnel();
            }
        }, "opal-apply").start();
    }

    private void opalTunnelOff(final OpalManager op, final int tid) {
        new Thread(new Runnable() {
            public void run() {
                try { op.setTunnelEnabled(tid, false); } catch (Exception ignored) {}
                opalUp = false; opalActive = "";
                op.restoreTunnel();
                ui.post(new Runnable() { public void run() {
                    Toast.makeText(SettingsActivity.this, Lang.t(SettingsActivity.this, "set.opal.off"), Toast.LENGTH_SHORT).show();
                    rebuild();
                }});
            }
        }, "opal-off").start();
    }

    /** OVPN: Profil-Liste als Dialog (wie Opal-Pick), aktiv markiert. */
    private void ovpnPick() {
        if (ovpn == null) return;
        if (!ovpn.isPermitted()) { ovpn.requestApiAccess(); return; }
        final List<de.blinkt.openvpn.api.APIVpnProfile> ps = ovpn.getProfiles();
        if (ps == null || ps.isEmpty()) {
            Toast.makeText(this, Lang.t(this, "set.ovpn.none"), Toast.LENGTH_SHORT).show();
            return;
        }
        final String activeUuid = ovpn.isConnected() ? ovpn.getConnectedUuid() : "";
        String[] names = new String[ps.size()];
        for (int i = 0; i < ps.size(); i++) {
            de.blinkt.openvpn.api.APIVpnProfile p = ps.get(i);
            String n = p.mName == null || p.mName.isEmpty() ? Lang.t(this, "set.ovpn.profil") : p.mName;
            boolean active = p.mUUID != null && p.mUUID.equals(activeUuid);
            names[i] = (active ? "\u25CF " : "") + n + (active ? " (" + Lang.t(this, "set.ovpn.activ") + ")" : "");
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle(Lang.t(this, "set.ovpn.pick.title"))
                .setItems(names, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        de.blinkt.openvpn.api.APIVpnProfile p = ps.get(w);
                        if (p.mUUID != null && p.mUUID.equals(activeUuid)) ovpn.disconnect();
                        else ovpn.startProfile(p.mUUID);
                    }
                })
                .setNeutralButton(Lang.t(this, "set.ovpn.off"), new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        ovpn.disconnect();
                    }
                })
                .setNegativeButton(Lang.t(this, "common.cancel"), null)
                .show();
    }

    // ---------- Adapter ----------

    private class ItemAdapter extends BaseAdapter {
        public int getCount() { return items.size(); }
        public Object getItem(int p) { return items.get(p); }
        public long getItemId(int p) { return p; }

        public View getView(int pos, View cv, ViewGroup parent) {
            Item it = items.get(pos);
            LinearLayoutWrap cell;
            if (cv instanceof LinearLayoutWrap) {
                cell = (LinearLayoutWrap) cv;
            } else {
                cell = new LinearLayoutWrap(SettingsActivity.this);
                cell.setOrientation(android.widget.LinearLayout.VERTICAL);
                cell.setPadding(dp(20), dp(14), dp(20), dp(14));
                TextView t = new TextView(SettingsActivity.this);
                t.setId(1);
                t.setTextSize(18);
                t.setTextColor(Color.WHITE);
                cell.addView(t, new android.widget.LinearLayout.LayoutParams(-1, -2));
                TextView s = new TextView(SettingsActivity.this);
                s.setId(2);
                s.setTextSize(13);
                s.setTextColor(Color.GRAY);
                s.setPadding(0, dp(3), 0, 0);
                cell.addView(s, new android.widget.LinearLayout.LayoutParams(-1, -2));
            }
            TextView tt = (TextView) cell.findViewById(1);
            tt.setText((it.dot ? "\u25CF " : "") + it.title);
            tt.setTextColor(it.dot ? Brand.GREEN : Color.WHITE);
            TextView sub = (TextView) cell.findViewById(2);
            sub.setText(it.sub == null ? "" : it.sub);
            sub.setVisibility(it.sub == null || it.sub.isEmpty() ? View.GONE : View.VISIBLE);
            cell.setBackground(Brand.cellBg(pos == selPos && it.enabled));
            cell.setAlpha(it.enabled ? 1f : 0.45f);
            return cell;
        }
    }

    /** LinearLayout die auch als View recycled werden kann. */
    private static class LinearLayoutWrap extends android.widget.LinearLayout {
        LinearLayoutWrap(Activity a) { super(a); }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent ev) {
        if (TvCursor.handleKey(this, ev)) return true;
        return super.dispatchKeyEvent(ev);
    }

    @Override protected void onResume() {
        super.onResume();
        if (ovpn != null) ovpn.refreshProfiles();
        rebuild();
    }

    @Override protected void onDestroy() {
        ui.removeCallbacks(ticker);
        if (ovpn != null) ovpn.unbind();
        super.onDestroy();
    }
}
