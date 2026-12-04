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
            A_OVPN_PICK = 12;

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
                Toast.makeText(SettingsActivity.this, "OVPN: " + msg, Toast.LENGTH_LONG).show();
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
        proxy.title = ProxyVpnService.tunnelActive ? "Proxy-Tunnel: LAEUFT" : "Proxy-Tunnel starten";
        proxy.sub = pm.getStatus();
        items.add(proxy);

        Item rot = new Item();
        rot.action = A_ROTATE; rot.title = "Neuen Proxy waehlen";
        rot.sub = "Rotiert den Server";
        items.add(rot);

        // --- Auto ---
        Item mode = new Item();
        mode.action = A_MODE;
        mode.title = "Auto-Modus: " + AutoGeo.modeLabel(AutoGeo.getMode(this));
        mode.sub = "Tippen = wechseln (aus/Proxy/VPN/Opal)";
        items.add(mode);

        Item land = new Item();
        land.action = A_COUNTRY;
        land.title = "Auto-Land: " + AutoGeo.countryLabel(AutoGeo.getCountry(this));
        land.sub = "Bevorzugtes Land fuer Proxy/VPN";
        items.add(land);

        // --- OVPN ---
        Item api = new Item();
        api.action = A_OVPN_API;
        api.title = "OpenVPN: API-Zugriff";
        api.sub = ovpn != null && ovpn.isPermitted() ? "Erlaubt - Profiles nutzbar" : "Einmalig in OpenVPN-App bestaetigen";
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
            pk.title = "OVPN: Profil waehlen";
            pk.dot = ovpn.isConnected() && !activeName.isEmpty();
            pk.sub = pk.dot ? "Verbunden: " + activeName
                    : "Profil aus der OpenVPN-App waehlen";
            items.add(pk);
        } else {
            Item none = new Item();
            none.action = A_INFO; none.enabled = false;
            none.title = ovpn != null && ovpn.isInstalled() ? "Keine OVPN-Profile" : "OpenVPN-App nicht installiert";
            items.add(none);
        }

        // --- Opal ---
        Item os = new Item();
        os.action = A_OPAL_STATUS;
        os.title = "Opal: Tunnel-Status";
        os.sub = OpalManager.isConfigured(this)
                ? OpalManager.getHost(this) : "Passwort noetig";
        items.add(os);

        Item opk = new Item();
        opk.action = A_OPAL_PICK; opk.title = "Opal: VPN-Profil waehlen";
        opk.dot = opalUp;
        opk.sub = opalUp ? "Verbunden: " + opalActive : "Exit-Server auf dem Router auswaehlen";
        items.add(opk);

        Item op = new Item();
        op.action = A_OPAL_PASS; op.title = "Opal: Passwort setzen";
        items.add(op);

        Item oh = new Item();
        oh.action = A_OPAL_HOST; oh.title = "Opal: Router-Adresse";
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

        Item info = new Item();
        info.action = A_INFO; info.enabled = false;
        info.title = "Rumbland 0.1.2";
        info.sub = "Rumble-Client fuer Android TV";
        items.add(info);

        if (list.getAdapter() != null) ((BaseAdapter) list.getAdapter()).notifyDataSetChanged();
        else list.setAdapter(new ItemAdapter());
    }

    // ---------- Aktionen ----------

    private void act(Item it) {
        switch (it.action) {
            case A_PROXY: toggleProxyTunnel(); break;
            case A_ROTATE:
                ProxyManager.get(this).rotate();
                Toast.makeText(this, "Neuer Proxy", Toast.LENGTH_SHORT).show();
                break;
            case A_MODE: cycleMode(); break;
            case A_COUNTRY: cycleCountry(); break;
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
            case A_OPAL_PASS: opalPassword(); break;
            case A_OPAL_HOST: opalHost(); break;
            case A_INFO: showInfo(it.arg); break;
        }
    }

    private void showInfo(String topic) {
        String title, msg;
        if ("opal".equals(topic)) {
            title = "Was ist Opal?";
            msg = "Opal ist ein GL.iNet-Router mit VPN-Firmware "
                    + "(GL.iNet Opal, aber auch Slate, Flint, Beryl, "
                    + "Puli u.a. - die API ist identisch).\n\n"
                    + "noetig: das Router-Admin-Passwort (root - steht "
                    + "auf dem Aufkleber bzw. in der Router-Weboberflaeche) "
                    + "und die Router-IP. Standard ist http://192.168.8.1; "
                    + "hat dein Router eine andere IP, unter 'Opal: "
                    + "Router-Adresse' eintragen. Ohne gesetzte Adresse "
                    + "wird sie automatisch am DHCP-Gateway erkannt.\n\n"
                    + "Der Tunnel laeuft dann netzwerkweit - PC, TV und "
                    + "Handy gehen ueber denselben Exit.";
        } else {
            title = "Kostenlose TCP-VPNs";
            msg = "Fuer Geo-Blocks ein VPN mit TCP-Protokoll waehlen "
                    + "(UDP wird in vielen Netzen gedrosselt).\n\n"
                    + "KOSTENLOS:\n"
                    + "- ProtonVPN Free: groesstes Free-Netz, "
                    + "OpenVPN-Profile mit TCP-Servern\n"
                    + "- hide.me Free: 10 GB/Monat, TCP-Server verfuegbar\n"
                    + "- Windscribe Free: 10 GB/Monat\n"
                    + "- VPN Jantit (vpnjantit.com): Free-OpenVPN-Accounts, "
                    + "TCP-Port 443, unbegrenzt, 62 Laender - Account "
                    + "haelt 7 Tage, taeglich neu erstellbar\n"
                    + "- VPNBook (vpnbook.com): Free-OpenVPN/PPTP, TCP 443, "
                    + "keine Registrierung - alt, nur Notfall\n"
                    + "- VPNGate/telexy.net: oeffentliche TCP-Server, "
                    + "keine Registrierung - unsicher, nur Notfall "
                    + "(in SysPilot als Notfall-Fleet pflegbar)\n\n"
                    + "GUENSTIG (Paid):\n"
                    + "- FastestVPN: Lifetime-Deals, viele TCP-Server, "
                    + "Apps fuer alle Geraete - beste Billig-Alternative\n\n"
                    + "Tipp: in der OpenVPN-App oder als Opal-Exit "
                    + "immer TCP-Profile waehlen (Namen mit 'tcp').";
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle(title).setMessage(msg)
                .setPositiveButton("OK", null).show();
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

    // ---------- Opal ----------

    private void opalPassword() {
        final android.widget.EditText et = new android.widget.EditText(this);
        et.setHint("Router-Passwort");
        et.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new android.app.AlertDialog.Builder(this)
                .setTitle("Opal-Passwort")
                .setView(et)
                .setPositiveButton("Speichern", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        OpalManager.setPassword(SettingsActivity.this, et.getText().toString().trim());
                        Toast.makeText(SettingsActivity.this, "Opal-Passwort gespeichert", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    private void opalHost() {
        final android.widget.EditText et = new android.widget.EditText(this);
        et.setText(OpalManager.getHost(this));
        new android.app.AlertDialog.Builder(this)
                .setTitle("Opal-Adresse")
                .setView(et)
                .setPositiveButton("Speichern", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        OpalManager.setHost(SettingsActivity.this, et.getText().toString().trim());
                    }
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    private void opalStatus() {
        if (!OpalManager.isConfigured(this)) {
            Toast.makeText(this, "Erst Passwort setzen", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, "Opal: verbinde ...", Toast.LENGTH_SHORT).show();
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
                                .append(" (").append(on ? "an" : "aus").append(")\n");
                    }
                    opalUp = up;
                    ui.post(new Runnable() { public void run() { rebuild(); }});
                    final String r = sb.length() == 0 ? "keine Tunnel" : sb.toString().trim();
                    ui.post(new Runnable() { public void run() {
                        new android.app.AlertDialog.Builder(SettingsActivity.this)
                                .setTitle("Opal-Status")
                                .setMessage(r)
                                .setPositiveButton("OK", null)
                                .show();
                    }});
                } catch (Exception e) {
                    final String m = e.getMessage() != null ? e.getMessage() : "Fehler";
                    ui.post(new Runnable() { public void run() {
                        Toast.makeText(SettingsActivity.this, "Opal: " + m, Toast.LENGTH_LONG).show();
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
            Toast.makeText(this, "Erst Opal-Passwort setzen", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, "Opal: verbinde mit Router ...", Toast.LENGTH_SHORT).show();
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
                    if (tun == null) throw new Exception("kein VPN-Tunnel auf dem Router");
                    tidBox[0] = tun.optInt("tunnel_id", -1);
                    JSONObject via = tun.optJSONObject("via");
                    if (via != null && "openvpn".equals(via.optString("type", ""))) {
                        viaBox[0] = via.optInt("group_id", -1);
                        viaBox[1] = via.optInt("client_id", -1);
                    }
                    cands.addAll(op.collectCandidates(AutoGeo.getCountry(SettingsActivity.this),
                            tidBox[0]));
                } catch (Exception e) {
                    final String m = e.getMessage() != null ? e.getMessage() : "Fehler";
                    ui.post(new Runnable() { public void run() {
                        Toast.makeText(SettingsActivity.this, "Opal: " + m, Toast.LENGTH_LONG).show();
                    }});
                    return;
                }
                if (cands.isEmpty()) {
                    ui.post(new Runnable() { public void run() {
                        Toast.makeText(SettingsActivity.this, "Opal: keine OVPN-Exits gefunden",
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
                                + (active ? " (aktiv)" : "");
                    }
                    new android.app.AlertDialog.Builder(SettingsActivity.this)
                            .setTitle("Opal: Exit waehlen")
                            .setItems(names, new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int w) {
                                    applyOpalCandidate(op, cands.get(w));
                                }
                            })
                            .setNeutralButton("Tunnel aus", new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int w) {
                                    opalTunnelOff(op, tid);
                                }
                            })
                            .setNegativeButton("Abbrechen", null)
                            .show();
                }});
            }
        }, "opal-pick").start();
    }

    /** Gewaehlten Opal-Exit setzen + Tunnel toggeln + Status pruefen. */
    private void applyOpalCandidate(final OpalManager op, final OpalManager.ExitCandidate c) {
        Toast.makeText(this, "Opal: verbinde " + c.name + " ...", Toast.LENGTH_SHORT).show();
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
                            up ? "Opal verbunden: " + c.name : "Opal: " + c.name + " fehlgeschlagen",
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
                    Toast.makeText(SettingsActivity.this, "Opal-Tunnel aus", Toast.LENGTH_SHORT).show();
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
            Toast.makeText(this, "Keine OVPN-Profile", Toast.LENGTH_SHORT).show();
            return;
        }
        final String activeUuid = ovpn.isConnected() ? ovpn.getConnectedUuid() : "";
        String[] names = new String[ps.size()];
        for (int i = 0; i < ps.size(); i++) {
            de.blinkt.openvpn.api.APIVpnProfile p = ps.get(i);
            String n = p.mName == null || p.mName.isEmpty() ? "Profil" : p.mName;
            boolean active = p.mUUID != null && p.mUUID.equals(activeUuid);
            names[i] = (active ? "\u25CF " : "") + n + (active ? " (aktiv)" : "");
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle("OVPN: Profil waehlen")
                .setItems(names, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        de.blinkt.openvpn.api.APIVpnProfile p = ps.get(w);
                        if (p.mUUID != null && p.mUUID.equals(activeUuid)) ovpn.disconnect();
                        else ovpn.startProfile(p.mUUID);
                    }
                })
                .setNeutralButton("Trennen", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        ovpn.disconnect();
                    }
                })
                .setNegativeButton("Abbrechen", null)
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
