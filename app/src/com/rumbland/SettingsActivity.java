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
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** Einstellungen: Proxy-Tunnel, Auto-Modus/Land, OpenVPN-Profile. */
public class SettingsActivity extends Activity {

    private static final int REQ_VPN = 42;
    private static final int REQ_OVPN = 43;

    private TextView proxyStatus, ovpnStatus, infoTxt;
    private Button proxyBtn, autoModeBtn, autoLandBtn;
    private LinearLayout ovpnList;
    private OvpnManager ovpn;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        public void run() { refreshStatus(); ui.postDelayed(this, 2000); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Store.init(this);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(50, 30, 50, 30);
        root.setBackgroundColor(Color.rgb(18, 18, 22));

        TextView title = new TextView(this);
        title.setText("Einstellungen");
        title.setTextColor(Color.rgb(255, 140, 0));
        title.setTextSize(26);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 20);
        root.addView(title);

        // ---- Proxy-Tunnel ----
        section(root, "Proxy-Tunnel (fuer Geo-Blocks)");
        proxyStatus = statusLine(root, "...");
        LinearLayout row1 = btnRow(root);
        proxyBtn = btn(row1, "Tunnel starten");
        proxyBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { toggleProxyTunnel(); }
        });
        Button rot = btn(row1, "Rotieren");
        rot.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                ProxyManager.get(SettingsActivity.this).rotate();
                Toast.makeText(SettingsActivity.this, "Neuer Proxy", Toast.LENGTH_SHORT).show();
            }
        });

        // ---- Auto ----
        section(root, "Auto-Modus (bei Geo-Block automatisch)");
        autoModeBtn = btn(root, "Modus: " + AutoGeo.modeLabel(AutoGeo.getMode(this)));
        autoModeBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { cycleMode(); }
        });
        autoLandBtn = btn(root, "Land: " + AutoGeo.countryLabel(AutoGeo.getCountry(this)));
        autoLandBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { cycleCountry(); }
        });

        // ---- OVPN ----
        section(root, "OpenVPN-Profile");
        ovpnStatus = statusLine(root, "...");
        ovpnList = new LinearLayout(this);
        ovpnList.setOrientation(LinearLayout.VERTICAL);
        root.addView(ovpnList);

        infoTxt = statusLine(root, "Rumbland 0.1.0 - Rumble-Client fuer Android TV");
        infoTxt.setPadding(0, 30, 0, 0);

        scroll.addView(root);
        setContentView(scroll);

        ovpn = new OvpnManager(this, new OvpnManager.Listener() {
            public void onState(String state, String message) {
                ui.post(new Runnable() { public void run() { refreshStatus(); }});
            }
            public void onProfiles(List<de.blinkt.openvpn.api.APIVpnProfile> ps) {
                ui.post(new Runnable() { public void run() { buildOvpnList(ps); }});
            }
            public void onError(String msg) {
                ui.post(new Runnable() { public void run() {
                    Toast.makeText(SettingsActivity.this, "OVPN: " + msg, Toast.LENGTH_LONG).show();
                }});
            }
        });
        ovpn.bind();
        ui.post(ticker);
    }

    private void section(LinearLayout root, String txt) {
        TextView t = new TextView(this);
        t.setText(txt);
        t.setTextColor(Color.rgb(255, 170, 60));
        t.setTextSize(17);
        t.setPadding(0, 26, 0, 8);
        root.addView(t);
    }

    private TextView statusLine(LinearLayout root, String txt) {
        TextView t = new TextView(this);
        t.setText(txt);
        t.setTextColor(Color.LTGRAY);
        t.setTextSize(14);
        t.setPadding(0, 4, 0, 4);
        root.addView(t);
        return t;
    }

    private LinearLayout btnRow(LinearLayout root) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(row);
        return row;
    }

    private Button btn(ViewGroup parent, String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(15);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp.setMargins(6, 6, 6, 6);
        parent.addView(b, lp);
        return b;
    }

    // ---------- Proxy-Tunnel ----------

    private void toggleProxyTunnel() {
        if (ProxyVpnService.tunnelActive) {
            Intent i = new Intent(this, ProxyVpnService.class);
            i.setAction(ProxyVpnService.ACTION_STOP);
            startService(i);
            return;
        }
        Intent prepare = VpnService.prepare(this);
        if (prepare != null) {
            startActivityForResult(prepare, REQ_VPN);
        } else {
            startProxyService();
        }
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
        if (req == REQ_OVPN) ovpn.onPermissionResult();
    }

    // ---------- Auto-Modus ----------

    private void cycleMode() {
        String[] modes = {AutoGeo.MODE_OFF, AutoGeo.MODE_PROXY, AutoGeo.MODE_VPN};
        String cur = AutoGeo.getMode(this);
        int idx = 0;
        for (int i = 0; i < modes.length; i++) if (modes[i].equals(cur)) idx = i;
        idx = (idx + 1) % modes.length;
        AutoGeo.setMode(this, modes[idx]);
        autoModeBtn.setText("Modus: " + AutoGeo.modeLabel(modes[idx]));
    }

    private void cycleCountry() {
        String[] keys = AutoGeo.countryKeys();
        String[] labels = AutoGeo.countryLabels();
        String cur = AutoGeo.getCountry(this);
        int idx = 0;
        for (int i = 0; i < keys.length; i++) if (keys[i].equals(cur)) idx = i;
        idx = (idx + 1) % keys.length;
        AutoGeo.setCountry(this, keys[idx]);
        autoLandBtn.setText("Land: " + labels[idx]);
    }

    // ---------- OVPN ----------

    private void buildOvpnList(List<de.blinkt.openvpn.api.APIVpnProfile> ps) {
        ovpnList.removeAllViews();
        if (ps == null || ps.isEmpty()) {
            TextView t = new TextView(this);
            t.setText(ovpn.isInstalled() ? "Keine Profile in OpenVPN-App" : "OpenVPN-App nicht installiert");
            t.setTextColor(Color.GRAY);
            t.setTextSize(14);
            ovpnList.addView(t);
            return;
        }
        final String country = AutoGeo.getCountry(this);
        for (final de.blinkt.openvpn.api.APIVpnProfile p : ps) {
            final Button b = btn(ovpnList, profileLabel(p));
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (!ovpn.isPermitted()) {
                        Intent i = ovpn.vpnPermissionIntent();
                        if (i != null) { startActivityForResult(i, REQ_OVPN); return; }
                    }
                    if (ovpn.isConnected()) ovpn.disconnect();
                    else ovpn.startProfile(p.mUUID);
                }
            });
        }
    }

    private String profileLabel(de.blinkt.openvpn.api.APIVpnProfile p) {
        return p.mName == null || p.mName.isEmpty() ? "Profil" : p.mName;
    }

    private void refreshStatus() {
        ProxyManager pm = ProxyManager.get(this);
        pm.ensureLoaded();
        StringBuilder sb = new StringBuilder();
        sb.append("Tunnel: ").append(ProxyVpnService.tunnelActive ? "AKTIV" : "aus");
        if (ProxyVpnService.tunnelActive) sb.append(" | ").append(pm.getStatus());
        else sb.append(" | ").append(pm.getStatus());
        proxyStatus.setText(sb.toString());
        proxyBtn.setText(ProxyVpnService.tunnelActive ? "Tunnel stoppen" : "Tunnel starten");
        ovpnStatus.setText("OpenVPN: " + (ovpn != null && ovpn.isConnected() ? "verbunden" : "getrennt")
                + (ovpn != null && ovpn.isInstalled() ? "" : " (App fehlt)"));
    }

    @Override protected void onResume() {
        super.onResume();
        refreshStatus();
        if (ovpn != null) ovpn.refreshProfiles();
    }

    @Override protected void onDestroy() {
        ui.removeCallbacks(ticker);
        if (ovpn != null) ovpn.unbind();
        super.onDestroy();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent ev) {
        if (TvCursor.handleKey(this, ev)) return true;
        return super.dispatchKeyEvent(ev);
    }
}
