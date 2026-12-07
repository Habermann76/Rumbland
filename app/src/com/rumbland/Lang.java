package com.rumbland;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * UI-Sprache: "system" (Geraet), "de", "en".
 * Alle sichtbaren Texte laufen ueber Lang.t("key") - DE ist
 * Default/Fallback. Auswahl: beim ersten Start + Einstellungen.
 */
public class Lang {

    private static final String K = "lang";
    private static final String K_SET = "lang_set";
    private static Context appCtx;

    // key -> {deutsch, english}
    private static final Map<String, String[]> T = new HashMap<>();
    static {
        // Main-Menue
        T.put("m.search",      new String[]{"Suche", "Search"});
        T.put("m.search.sub",  new String[]{"WWE & mehr", "WWE & more"});
        T.put("m.live",        new String[]{"Live", "Live"});
        T.put("m.live.sub",    new String[]{"Gerade live", "Live now"});
        T.put("m.featured",    new String[]{"Empfohlen", "Recommended"});
        T.put("m.featured.sub",new String[]{"Top-Videos", "Top videos"});
        T.put("m.pills",       new String[]{"Kategorien", "Categories"});
        T.put("m.pills.sub",   new String[]{"Sports, News, WWE...", "Sports, News, WWE..."});
        T.put("m.subs",        new String[]{"Meine Abos", "My subscriptions"});
        T.put("m.subs.sub",    new String[]{"Subscription-Feed", "Subscription feed"});
        T.put("m.following",   new String[]{"Folge ich", "Following"});
        T.put("m.following.sub",new String[]{"Gefollowte Kanaele", "Followed channels"});
        T.put("m.watchlater",  new String[]{"Watch Later", "Watch Later"});
        T.put("m.watchlater.sub",new String[]{"Merkliste", "Watchlist"});
        T.put("m.favorites",   new String[]{"Favoriten", "Favorites"});
        T.put("m.favorites.sub",new String[]{"Meine Favoriten", "My favorites"});
        T.put("m.shorts",      new String[]{"Shorts", "Shorts"});
        T.put("m.shorts.sub",  new String[]{"Kurzvideos", "Short videos"});
        T.put("m.settings",    new String[]{"Einstellungen", "Settings"});
        T.put("m.settings.sub",new String[]{"Proxy, VPN, Auto", "Proxy, VPN, Auto"});
        T.put("m.login",       new String[]{"Anmelden", "Log in"});
        T.put("m.logout",      new String[]{"Abmelden", "Log out"});
        T.put("m.login.sub",   new String[]{"Rumble-Account", "Rumble account"});
        T.put("m.loggedin",    new String[]{"Angemeldet als ", "Logged in as "});
        T.put("m.notloggedin", new String[]{"Nicht angemeldet - Login fuer Abos & Watch Later", "Not logged in - login for subs & Watch Later"});
        T.put("m.tunnel",      new String[]{"Tunnel: ", "Tunnel: "});
        T.put("m.auto",        new String[]{"Auto: ", "Auto: "});

        // Grid-Titel
        T.put("g.live",        new String[]{"Live", "Live"});
        T.put("g.featured",    new String[]{"Empfohlen", "Recommended"});
        T.put("g.pills",       new String[]{"Kategorien", "Categories"});
        T.put("g.collection",  new String[]{"Sammlung", "Collection"});
        T.put("g.channel",     new String[]{"Kanal", "Channel"});
        T.put("g.subs",        new String[]{"Meine Abos", "My subscriptions"});
        T.put("g.following",   new String[]{"Folge ich", "Following"});
        T.put("g.watchlater",  new String[]{"Watch Later", "Watch Later"});
        T.put("g.favorites",   new String[]{"Favoriten", "Favorites"});
        T.put("g.shorts",      new String[]{"Shorts", "Shorts"});

        // Allgemein
        T.put("common.loading",    new String[]{"Lade...", "Loading..."});
        T.put("common.error",      new String[]{"Fehler: ", "Error: "});
        T.put("common.unknown",    new String[]{"unbekannt", "unknown"});
        T.put("common.cancel",     new String[]{"Abbrechen", "Cancel"});
        T.put("common.ok",         new String[]{"OK", "OK"});
        T.put("common.close",      new String[]{"Zu", "Close"});
        T.put("common.save",       new String[]{"Speichern", "Save"});
        T.put("common.later",      new String[]{"Spaeter", "Later"});
        T.put("common.play",       new String[]{"Abspielen", "Play"});
        T.put("common.resume",     new String[]{"Weiter", "Resume"});
        T.put("common.channel",    new String[]{"Kanal", "Channel"});
        T.put("common.follow",     new String[]{"Folgen", "Follow"});
        T.put("common.unfollow",   new String[]{"Entfolgen", "Unfollow"});
        T.put("common.following",  new String[]{"Folge...", "Following..."});
        T.put("common.unfollowing",new String[]{"Entfolge...", "Unfollowing..."});
        T.put("common.followed",   new String[]{"Gefolgt", "Followed"});
        T.put("common.unfollowed", new String[]{"Entfolgt", "Unfollowed"});
        T.put("common.fav",        new String[]{"Favorit", "Favorite"});
        T.put("common.fav_updated",new String[]{"Favorit aktualisiert", "Favorite updated"});
        T.put("common.fav_added",  new String[]{"Zur Merkliste hinzugefuegt", "Added to watchlist"});
        T.put("common.videos",     new String[]{" Videos", " videos"});
        T.put("common.noresults",  new String[]{"Keine Ergebnisse", "No results"});
        T.put("common.loginneeded",new String[]{"Login noetig", "Login required"});
        T.put("common.novideoid",  new String[]{"Keine Video-ID", "No video ID"});
        T.put("common.channelid",  new String[]{"Kanal-ID fehlt", "Channel ID missing"});
        T.put("common.channelid2", new String[]{"Kanal-ID unbekannt", "Channel ID unknown"});
        T.put("common.channelslug",new String[]{"Kanal-Slug unbekannt", "Channel slug unknown"});
        T.put("common.channelnotfound", new String[]{"Kanal nicht gefunden", "Channel not found"});
        T.put("common.channelinfowait", new String[]{"Kanal-Info noch nicht geladen", "Channel info not loaded yet"});
        T.put("common.fav_add",   new String[]{"Als Favorit", "Add to favorites"});
        T.put("common.fav_remove",new String[]{"Favorit entfernen", "Remove favorite"});
        T.put("common.watchlater",new String[]{"Watch Later", "Watch Later"});
        T.put("g.recvids",        new String[]{" Empfohlene Videos", " recommended videos"});
        T.put("g.catscount",      new String[]{" Kategorien (Tippen = Suche)", " categories (tap = search)"});
        T.put("g.favcount",       new String[]{" Favoriten", " favorites"});
        T.put("g.chancount",      new String[]{" Kanaele", " channels"});
        T.put("s.last",           new String[]{"Zuletzt: ", "Last: "});
        T.put("s.geoblock",       new String[]{" (Geo-Block - Proxy in den Einstellungen)", " (geo-block - set proxy in settings)"});
        T.put("g.views",          new String[]{"Views", "Views"});
        T.put("common.fav_removed",new String[]{"Favorit entfernt", "Favorite removed"});
        T.put("api.nosalts",      new String[]{"Keine Salts erhalten", "No salts received"});
        T.put("api.2fa",          new String[]{"2FA erforderlich - noch nicht unterstuetzt", "2FA required - not supported yet"});
        T.put("api.loginfail",    new String[]{"Login fehlgeschlagen", "Login failed"});
        T.put("api.loginfail2",   new String[]{"Login fehlgeschlagen (kein Session-Token)", "Login failed (no session token)"});
        T.put("api.nocode",       new String[]{"Kein Pairing-Code erhalten", "No pairing code received"});
        T.put("api.badverify",    new String[]{"Ungueltige Verify-Antwort", "Invalid verify response"});
        T.put("api.nosess",       new String[]{"Kein Session-Token in Antwort", "No session token in response"});
        T.put("opal.nopw",        new String[]{"Opal-Passwort nicht gesetzt", "Opal password not set"});
        T.put("opal.alg",         new String[]{"Opal: nur sha256-crypt (alg 5) unterstuetzt, Router hat alg ", "Opal: only sha256-crypt (alg 5) supported, router has alg "});
        T.put("opal.nosid",       new String[]{"Opal-Login ohne sid", "Opal login without sid"});
        T.put("ovpn.api.title",   new String[]{"OpenVPN-Steuerung erlauben", "Allow OpenVPN control"});
        T.put("ovpn.api.msg",     new String[]{"Damit Rumbland OpenVPN-Profile starten und trennen kann, muss die OpenVPN-App dies einmalig freigeben.\n\nGleich oeffnet sich die OpenVPN-App mit einem Bestaetigungsdialog - bitte dort mit OK bestaetigen.",
                                       "So that Rumbland can start and disconnect OpenVPN profiles, the OpenVPN app must allow this once.\n\nThe OpenVPN app will open with a confirmation dialog - please confirm with OK there."});
        T.put("ovpn.api.fail",    new String[]{"OpenVPN-Freigabe fehlgeschlagen: ", "OpenVPN permission failed: "});
        T.put("ovpn.err.reach",   new String[]{"OpenVPN-App nicht erreichbar: ", "OpenVPN app unreachable: "});
        T.put("ovpn.err.conn",    new String[]{"nicht verbunden", "not connected"});
        T.put("ovpn.err.load",    new String[]{"Profile laden fehlgeschlagen: ", "Failed to load profile: "});
        T.put("common.mouse",     new String[]{"Maus an - OK klickt, MENU/BACK aus", "Mouse on - OK clicks, MENU/BACK off"});
        T.put("auto.mode.off",    new String[]{"aus", "off"});
        T.put("auto.country.any", new String[]{"auto (beliebiges Land)", "auto (any country)"});
        T.put("country.us",       new String[]{"USA", "USA"});
        T.put("country.de",       new String[]{"Deutschland", "Germany"});
        T.put("country.nl",       new String[]{"Niederlande", "Netherlands"});
        T.put("country.gb",       new String[]{"United Kingdom", "United Kingdom"});
        T.put("country.fr",       new String[]{"Frankreich", "France"});

        // Login
        T.put("l.title",       new String[]{"Rumble Login", "Rumble Login"});
        T.put("l.hint",        new String[]{"Fuer Abos, Watch Later & Follow", "For subs, Watch Later & Follow"});
        T.put("l.user",        new String[]{"Benutzername / E-Mail", "Username / E-mail"});
        T.put("l.pass",        new String[]{"Passwort", "Password"});
        T.put("l.login",       new String[]{"Anmelden", "Log in"});
        T.put("l.pair",        new String[]{"Per Code anmelden (empfohlen)", "Pairing code (recommended)"});
        T.put("l.pair.hint",   new String[]{"Oeffne auf Handy oder PC:\nrumble.com/pair", "Open on phone or PC:\nrumble.com/pair"});
        T.put("l.pair.wait",   new String[]{"Code eingeben und warten...", "Enter code and wait..."});
        T.put("l.pair.cancel", new String[]{"Abbrechen", "Cancel"});
        T.put("l.needfields",  new String[]{"Bitte Benutzername und Passwort eingeben", "Please enter username and password"});
        T.put("l.running",     new String[]{"Login laeuft...", "Logging in..."});
        T.put("l.loggedin",    new String[]{"Angemeldet als ", "Logged in as "});
        T.put("l.failed",      new String[]{"Login fehlgeschlagen: ", "Login failed: "});
        T.put("l.pair.req",    new String[]{"Pairing-Code wird angefordert...", "Requesting pairing code..."});
        T.put("l.pair.waittv", new String[]{"Warte auf Bestaetigung auf rumble.com/tv ...", "Waiting for confirmation on rumble.com/tv ..."});
        T.put("l.pair.expired",new String[]{"Code abgelaufen - bitte erneut versuchen", "Code expired - please try again"});
        T.put("l.pair.waiting",new String[]{"Warte auf Bestaetigung ... (", "Waiting for confirmation ... ("});
        T.put("l.pair.denied", new String[]{"Login abgelehnt: ", "Login denied: "});
        T.put("l.pair.retry",  new String[]{"Verbindungsfehler, neuer Versuch ... (", "Connection error, retrying ... ("});

        // Suche
        T.put("s.hint",      new String[]{"Suchen auf Rumble... (z.B. WWE, WWE Raw, Cody Rhodes)", "Search Rumble... (e.g. WWE, WWE Raw, Cody Rhodes)"});
        T.put("s.go",        new String[]{"Suchen", "Search"});
        T.put("s.empty",     new String[]{"Suchbegriff eingeben - Ergebnisse erscheinen automatisch", "Enter a search term - results appear automatically"});
        T.put("s.searching", new String[]{"Suche: ", "Searching: "});
        T.put("s.results",   new String[]{" Videos, ", " videos, "});
        T.put("s.channels",  new String[]{" Kanaele fuer \"", " channels for \""});

        // Player
        T.put("p.tunnel",      new String[]{"Tunnel wird aufgebaut - neuer Versuch...", "Tunnel starting - retry..."});
        T.put("p.buffer",      new String[]{"Puffert - Proxy/VPN in den Einstellungen noetig?", "Buffering - proxy/VPN needed in settings?"});
        T.put("p.lowerq",      new String[]{"Leitung schwach - Qualitaet wird gesenkt...", "Weak connection - lowering quality..."});
        T.put("p.video",       new String[]{"Video", "Video"});
        T.put("p.loading",     new String[]{"Video-Details werden geladen...", "Loading video details..."});
        T.put("p.nostreams",   new String[]{"Keine Streams gefunden", "No streams found"});
        T.put("p.playable",    new String[]{"Keine abspielbaren Streams", "No playable streams"});
        T.put("p.auto",        new String[]{"Automatisch (beste Qualitaet)", "Automatic (best quality)"});
        T.put("p.buffering",   new String[]{"Puffert: ", "Buffering: "});
        T.put("p.err",         new String[]{"Wiedergabefehler: ", "Playback error: "});
        T.put("p.hls",         new String[]{"Auto (adaptive - empfohlen)", "Auto (adaptive - recommended)"});

        // Donate
        T.put("d.title",   new String[]{"Rumbland - Unterstuetzen?", "Rumbland - Support?"});
        T.put("d.kofi",    new String[]{"Ko-fi oeffnen", "Open Ko-fi"});
        T.put("d.purpose", new String[]{
            "Rumbland - ein kleiner Rumble-Client fuer den TV.\n\n"
          + "Eigentlich habe ich die App gebaut, um mit einer guten Freundin Wrestling zu schauen. Dabei habe ich auf Rumble so viel Interessantes entdeckt, dass ein richtiger Client her musste.\n\n"
          + "Die App ist in meiner Freizeit entstanden - 'Vibe Coding' macht zwar Spass, kostet aber auch etwas. Wenn Herbert und die kostenlosen API-Keys nicht mehr reichen, hilft ein kleiner Beitrag auf Ko-fi: fuer mehr Kaffee und L-Theanin.\n\n"
          + "Danke fuers Ausprobieren!",
            "Rumbland - a small Rumble client for TV.\n\n"
          + "I actually built the app to watch wrestling with a good friend. Along the way I discovered so much interesting stuff on Rumble that a proper client had to happen.\n\n"
          + "The app was made in my spare time - 'vibe coding' is fun, but it costs something. If Herbert and the free API keys aren't enough anymore, a small contribution on Ko-fi helps: for more coffee and L-theanine.\n\n"
          + "Thanks for trying it out!"});

        // Settings (Titel/Subs)
        T.put("set.proxy.on",   new String[]{"Proxy-Tunnel: LAEUFT", "Proxy tunnel: RUNNING"});
        T.put("set.proxy.off",  new String[]{"Proxy-Tunnel starten", "Start proxy tunnel"});
        T.put("set.rotate",     new String[]{"Neuen Proxy waehlen", "Pick new proxy"});
        T.put("set.rotate.sub", new String[]{"Rotiert den Server", "Rotates the server"});
        T.put("set.proxy.pick",     new String[]{"Proxy waehlen", "Pick proxy"});
        T.put("set.proxy.picksub",  new String[]{"Bestimmten Server aus der Liste", "Pick a specific server"});
        T.put("set.proxy.pick.title",new String[]{"Proxy waehlen", "Pick proxy"});
        T.put("set.proxy.none",     new String[]{"Keine Proxies - Listen werden geladen", "No proxies - loading lists"});
        T.put("set.proxy.reload",   new String[]{"Proxies neu laden", "Reload proxy lists"});
        T.put("set.proxy.reloading",new String[]{"Proxy-Listen werden neu geladen", "Reloading proxy lists"});
        T.put("set.proxy.eigen",    new String[]{"(eigen)", "(custom)"});
        T.put("set.proxy.custom",   new String[]{"Eigene Proxies ...", "Custom proxies ..."});
        T.put("set.proxy.custom.y", new String[]{"Eigen-/Paid-Proxies eingetragen", "Custom/paid proxies set"});
        T.put("set.proxy.custom.n", new String[]{"Keine eigene Proxy-Liste", "No custom proxy list"});
        T.put("set.proxy.custom.title",new String[]{"Eigene / Paid-Proxies", "Custom / paid proxies"});
        T.put("set.proxy.custom.hint", new String[]{"Eine Zeile pro Proxy: socks5://[user:pass@]host:port oder host:port:user:pass", "One proxy per line: socks5://[user:pass@]host:port or host:port:user:pass"});
        T.put("set.proxy.custom.msg",  new String[]{"Eigene Proxies (auch Paid) haben Vorrang vor Free-Listen.", "Custom proxies (incl. paid) take priority over free lists."});
        T.put("set.proxy.custom.saved",new String[]{"Proxies gespeichert", "Proxies saved"});
        T.put("set.mode",       new String[]{"Auto-Modus: ", "Auto mode: "});
        T.put("set.mode.sub",   new String[]{"Tippen = wechseln (aus/Proxy/VPN/Opal)", "Tap = switch (off/Proxy/VPN/Opal)"});
        T.put("set.country",    new String[]{"Auto-Land: ", "Auto country: "});
        T.put("set.country.sub",new String[]{"Bevorzugtes Land fuer Proxy/VPN", "Preferred country for proxy/VPN"});
        T.put("set.quality",    new String[]{"Videoqualitaet: ", "Video quality: "});
        T.put("set.q.ask",      new String[]{"Jedes Mal fragen", "Ask every time"});
        T.put("set.q.auto",     new String[]{"Auto (adaptive)", "Auto (adaptive)"});
        T.put("set.quality.sub",new String[]{"Qualitaet festlegen oder jedes Mal waehlen", "Fix quality or pick every time"});
        T.put("set.vfit",       new String[]{"Videoformat: ", "Video format: "});
        T.put("set.vfit.on",    new String[]{"Anpassen (Shorts korrekt)", "Fit (shorts correct)"});
        T.put("set.vfit.off",   new String[]{"Fullscreen (gestreckt)", "Fullscreen (stretched)"});
        T.put("set.vfit.sub",   new String[]{"Hochformat-Videos (9:16) ohne Verzerrung anzeigen", "Show vertical videos (9:16) without distortion"});
        T.put("set.buffer",     new String[]{"Pufferung: ", "Buffering: "});
        T.put("set.buffer.on",  new String[]{"Max - schlechte Leitung", "Max - bad connection"});
        T.put("set.buffer.off", new String[]{"Normal", "Normal"});
        T.put("set.buffer.sub", new String[]{"Tippen = umschalten (mehr Vorpuffer = weniger Ruckler)", "Tap = toggle (more prebuffer = fewer stalls)"});
        T.put("set.ovpn.api",   new String[]{"OpenVPN: API-Zugriff", "OpenVPN: API access"});
        T.put("set.ovpn.api.y", new String[]{"Erlaubt - Profiles nutzbar", "Allowed - profiles usable"});
        T.put("set.ovpn.api.n", new String[]{"Einmalig in OpenVPN-App bestaetigen", "Confirm once in OpenVPN app"});
        T.put("set.ovpn.pick",  new String[]{"OVPN: Profil waehlen", "OVPN: pick profile"});
        T.put("set.ovpn.conn",  new String[]{"Verbunden: ", "Connected: "});
        T.put("set.ovpn.picksub",new String[]{"Profil aus der OpenVPN-App waehlen", "Pick a profile from the OpenVPN app"});
        T.put("set.ovpn.none",  new String[]{"Keine OVPN-Profile", "No OVPN profiles"});
        T.put("set.ovpn.noapp", new String[]{"OpenVPN-App nicht installiert", "OpenVPN app not installed"});
        T.put("set.opal.status",new String[]{"Opal: Tunnel-Status", "Opal: tunnel status"});
        T.put("set.opal.needpw",new String[]{"Passwort noetig", "Password needed"});
        T.put("set.opal.pick",  new String[]{"Opal: VPN-Profil waehlen", "Opal: pick VPN profile"});
        T.put("set.opal.picksub",new String[]{"Exit-Server auf dem Router auswaehlen", "Pick exit server on the router"});
        T.put("set.opal.pass",  new String[]{"Opal: Passwort setzen", "Opal: set password"});
        T.put("set.opal.host",  new String[]{"Opal: Router-Adresse", "Opal: router address"});
        T.put("set.update",     new String[]{"Update pruefen", "Check for updates"});
        T.put("set.update.sub", new String[]{"GitHub-Release: laden + installieren", "GitHub release: download + install"});
        T.put("upd.title",      new String[]{"Update verfuegbar", "Update available"});
        T.put("upd.checking",   new String[]{"Pruefe auf Updates...", "Checking for updates..."});
        T.put("upd.dl",         new String[]{"Lade Update herunter...", "Downloading update..."});
        T.put("upd.install",    new String[]{"Herunterladen & Installieren", "Download & Install"});
        T.put("upd.none",       new String[]{"du bist aktuell", "you are up to date"});
        T.put("upd.fail",       new String[]{"Update-Check fehlgeschlagen", "Update check failed"});
        T.put("set.lang",       new String[]{"Sprache", "Language"});
        T.put("set.info",       new String[]{"Rumble-Client fuer Android TV", "Rumble client for Android TV"});
        T.put("set.opal.pw.title",new String[]{"Opal-Passwort", "Opal password"});
        T.put("set.opal.pw.hint", new String[]{"Router-Passwort", "Router password"});
        T.put("set.opal.pw.saved",new String[]{"Opal-Passwort gespeichert", "Opal password saved"});
        T.put("set.opal.host.title",new String[]{"Opal-Adresse", "Opal address"});
        T.put("set.opal.status.title",new String[]{"Opal-Status", "Opal status"});
        T.put("set.opal.pick.title",new String[]{"Opal: Exit waehlen", "Opal: pick exit"});
        T.put("set.opal.off",   new String[]{"Tunnel aus", "Tunnel off"});
        T.put("set.opal.conn2", new String[]{"Opal verbunden: ", "Opal connected: "});
        T.put("set.opal.fail",  new String[]{"Opal: ", "Opal: "});
        T.put("set.opal.noexit",new String[]{"Opal: keine OVPN-Exits gefunden", "Opal: no OVPN exits found"});
        T.put("set.opal.nowifi",new String[]{"Opal: kein VPN-Tunnel auf dem Router", "Opal: no VPN tunnel on router"});
        T.put("set.opal.needpw2",new String[]{"Erst Opal-Passwort setzen", "Set Opal password first"});
        T.put("set.opal.conn",  new String[]{"Opal: verbinde ...", "Opal: connecting..."});
        T.put("set.opal.status2",new String[]{"Opal: verbinde mit Router ...", "Opal: connecting to router..."});
        T.put("set.opal.tunnels",new String[]{"keine Tunnel", "no tunnels"});
        T.put("set.opal.statusname",new String[]{"Opal: ", "Opal: "});
        T.put("set.ovpn.pick.title",new String[]{"OVPN: Profil waehlen", "OVPN: pick profile"});
        T.put("set.ovpn.off",   new String[]{"Trennen", "Disconnect"});
        T.put("set.ovpn.sw",    new String[]{"Wechseln", "Switch"});
        T.put("set.ovpn.activ", new String[]{"aktiv", "active"});
        T.put("set.ovpn.connecting",new String[]{"Verbinde...", "Connecting..."});
        T.put("set.ovpn.err",   new String[]{"OVPN: ", "OVPN: "});
        T.put("set.version",    new String[]{"Rumbland 0.1.7", "Rumbland 0.1.7"});

        // Sprache
        T.put("lang.system",      new String[]{"Automatisch (System)", "Automatic (system)"});
        T.put("lang.pick.title",  new String[]{"Sprache waehlen", "Choose language"});
        T.put("lang.settings",    new String[]{"Sprache: ", "Language: "});

        // Settings - nachtraeglich
        T.put("set.newproxy",     new String[]{"Neuer Proxy", "New proxy"});
        T.put("set.opal.on",      new String[]{"an", "on"});
        T.put("set.opal.off",     new String[]{"aus", "off"});
        T.put("set.ovpn.profil",  new String[]{"Profil", "Profile"});
        T.put("info.opal.title",  new String[]{"Was ist Opal?", "What is Opal?"});
        T.put("info.opal.msg", new String[]{
            "Opal ist ein GL.iNet-Router mit VPN-Firmware (GL.iNet Opal, aber auch Slate, Flint, Beryl, Puli u.a. - die API ist identisch).\n\n"
          + "noetig: das Router-Admin-Passwort (root - steht auf dem Aufkleber bzw. in der Router-Weboberflaeche) und die Router-IP. Standard ist http://192.168.8.1; hat dein Router eine andere IP, unter 'Opal: Router-Adresse' eintragen. Ohne gesetzte Adresse wird sie automatisch am DHCP-Gateway erkannt.\n\n"
          + "Der Tunnel laeuft dann netzwerkweit - PC, TV und Handy gehen ueber denselben Exit.",
            "Opal is a GL.iNet router running VPN firmware (GL.iNet Opal, but also Slate, Flint, Beryl, Puli etc. - the API is identical).\n\n"
          + "needed: the router admin password (root - on the label or in the router web UI) and the router IP. Default is http://192.168.8.1; if your router has a different IP, set it under 'Opal: router address'. Without a configured address it is detected automatically via the DHCP gateway.\n\n"
          + "The tunnel then runs network-wide - PC, TV and phone share the same exit."});
        T.put("info.vpn.title",   new String[]{"Kostenlose TCP-VPNs", "Free TCP VPNs"});
        T.put("info.vpn.msg", new String[]{
            "Fuer Geo-Blocks ein VPN mit TCP-Protokoll waehlen (UDP wird in vielen Netzen gedrosselt).\n\n"
          + "KOSTENLOS:\n"
          + "- ProtonVPN Free: groesstes Free-Netz, OpenVPN-Profile mit TCP-Servern\n"
          + "- hide.me Free: 10 GB/Monat, TCP-Server verfuegbar\n"
          + "- Windscribe Free: 10 GB/Monat\n"
          + "- VPN Jantit (vpnjantit.com): Free-OpenVPN-Accounts, TCP-Port 443, unbegrenzt, 62 Laender - Account haelt 7 Tage, taeglich neu erstellbar\n"
          + "- VPNBook (vpnbook.com): Free-OpenVPN/PPTP, TCP 443, keine Registrierung - alt, nur Notfall\n"
          + "- VPNGate/telexy.net: oeffentliche TCP-Server, keine Registrierung - unsicher, nur Notfall (in SysPilot als Notfall-Fleet pflegbar)\n\n"
          + "GUENSTIG (Paid):\n"
          + "- FastestVPN: Lifetime-Deals, viele TCP-Server, Apps fuer alle Geraete - beste Billig-Alternative\n\n"
          + "Tipp: in der OpenVPN-App oder als Opal-Exit immer TCP-Profile waehlen (Namen mit 'tcp').",
            "For geo-blocks pick a VPN with TCP protocol (UDP is throttled in many networks).\n\n"
          + "FREE:\n"
          + "- ProtonVPN Free: largest free network, OpenVPN profiles with TCP servers\n"
          + "- hide.me Free: 10 GB/month, TCP servers available\n"
          + "- Windscribe Free: 10 GB/month\n"
          + "- VPN Jantit (vpnjantit.com): free OpenVPN accounts, TCP port 443, unlimited, 62 countries - account lasts 7 days, renewable daily\n"
          + "- VPNBook (vpnbook.com): free OpenVPN/PPTP, TCP 443, no registration - old, emergency only\n"
          + "- VPNGate/telexy.net: public TCP servers, no registration - insecure, emergency only (maintained as emergency fleet in SysPilot)\n\n"
          + "CHEAP (Paid):\n"
          + "- FastestVPN: lifetime deals, many TCP servers, apps for all devices - best budget alternative\n\n"
          + "Tip: in the OpenVPN app or as Opal exit always pick TCP profiles (names with 'tcp')."});
    }

    public static Context app() { return appCtx; }

    public static String get(Context c) {
        appCtx = c.getApplicationContext();
        String v = c.getSharedPreferences("rumbland", Context.MODE_PRIVATE).getString(K, "system");
        return v == null ? "system" : v;
    }

    public static boolean isChosen(Context c) {
        return c.getSharedPreferences("rumbland", Context.MODE_PRIVATE).getBoolean(K_SET, false);
    }

    public static void set(Context c, String lang) {
        c.getSharedPreferences("rumbland", Context.MODE_PRIVATE).edit()
                .putString(K, lang).putBoolean(K_SET, true).apply();
    }

    /** Effektive Sprache: "system" -> Geraete-Sprache (de-Fallback). */
    private static String effective(Context c) {
        String v = get(c);
        if (!"system".equals(v)) return v;
        try {
            Locale l;
            if (Build.VERSION.SDK_INT >= 24) {
                LocaleList ll = LocaleList.getDefault();
                l = ll.isEmpty() ? Locale.getDefault() : ll.get(0);
            } else l = Locale.getDefault();
            return l.getLanguage().startsWith("de") ? "de" : "en";
        } catch (Exception e) { return "de"; }
    }

    public static String t(Context c, String key) {
        appCtx = c.getApplicationContext();
        return t0(key, effective(c));
    }

    /** Variant ohne Context - fuer Exception-Texte aus API-Klassen. */
    public static String t(String key) {
        Context c = appCtx;
        if (c == null) {
            String[] pair = T.get(key);
            return pair == null ? key : pair[0];
        }
        return t(c, key);
    }

    private static String t0(String key, String lang) {
        String[] pair = T.get(key);
        if (pair == null) return key;
        return "en".equals(lang) ? pair[1] : pair[0];
    }

    public static String label(Context c) {
        String v = get(c);
        if ("system".equals(v)) return t(c, "lang.system");
        return "en".equals(v) ? "English" : "Deutsch";
    }

    /** Dialog-Auswahl beim ersten Start / in den Einstellungen. */
    public static void pick(Activity act, Runnable onDone) {
        final String[] vals = {"system", "de", "en"};
        final String[] names = {t(act, "lang.system"), "Deutsch", "English"};
        String cur = get(act);
        int sel = 0;
        for (int i = 0; i < vals.length; i++) if (vals[i].equals(cur)) sel = i;
        new android.app.AlertDialog.Builder(act)
                .setTitle(t(act, "lang.pick.title"))
                .setSingleChoiceItems(names, sel, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        set(act, vals[w]);
                        d.dismiss();
                        act.recreate();
                        if (onDone != null) onDone.run();
                    }
                })
                .setNegativeButton(t(act, "common.cancel"), null)
                .show();
    }

    /** Resources-Konfiguration an die gewaehlte Sprache anpassen. */
    public static Context wrap(Context c) {
        String v = get(c);
        if ("system".equals(v)) return c;
        Locale loc = "en".equals(v) ? Locale.ENGLISH : Locale.GERMAN;
        Configuration cfg = new Configuration(c.getResources().getConfiguration());
        cfg.setLocale(loc);
        if (Build.VERSION.SDK_INT >= 17) return c.createConfigurationContext(cfg);
        c.getResources().updateConfiguration(cfg, c.getResources().getDisplayMetrics());
        return c;
    }
}
