package com.rumbland;

import android.app.Activity;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.widget.Toast;

/**
 * Auto-Geo-Helfer: bei GeoBlockedException den Proxy-Tunnel starten
 * (Modus proxy/vpn aus AutoGeo) und den Aufruf wiederholen.
 * OVPN-Auto-Start ist manuell ueber Einstellungen moeglich.
 */
public class GeoAuto {

    public static final int STARTED = 1;        // Tunnel wurde gestartet
    public static final int ALREADY = 2;        // Tunnel laeuft schon
    public static final int NEEDS_CONSENT = 3;  // VPN-Freigabe noetig
    public static final int OFF = 4;            // Auto-Modus aus

    /** Versucht, einen Tunnel fuer den aktuellen Auto-Modus zu starten. */
    public static int ensureTunnel(Activity act) {
        if (ProxyVpnService.tunnelActive) return ALREADY;
        String mode = AutoGeo.getMode(act);
        if (AutoGeo.MODE_OFF.equals(mode)) return OFF;
        // Opal-Modus: Router-VPN deckt das ganze Netz ab - eigener
        // Tunnel muss aus sein, sonst laeuft Traffic am Router vorbei.
        if (AutoGeo.MODE_OPAL.equals(mode)) {
            if (ProxyVpnService.tunnelActive) {
                Intent stop = new Intent(act, ProxyVpnService.class);
                stop.setAction(ProxyVpnService.ACTION_STOP);
                act.startService(stop);
            }
            return ALREADY;
        }
        // proxy UND vpnmodus nutzen den App-Tunnel (OVPN-Profile sind manuell)
        Intent prepare = VpnService.prepare(act);
        if (prepare != null) {
            Toast.makeText(act,
                    "VPN-Freigabe noetig: Einstellungen -> Proxy-Tunnel",
                    Toast.LENGTH_LONG).show();
            return NEEDS_CONSENT;
        }
        Intent i = new Intent(act, ProxyVpnService.class);
        i.setAction(ProxyVpnService.ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) {
            try { act.startForegroundService(i); }
            catch (Exception e) { act.startService(i); }
        } else {
            act.startService(i);
        }
        return STARTED;
    }
}
