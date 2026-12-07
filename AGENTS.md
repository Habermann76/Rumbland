# Rumbland – verbindliche Arbeitsregeln für alle KI-Modelle

Android-TV-Rumble-Client (ersetzt die unbrauchbare offizielle App).
Gebaut auf dem Cumiland-Code (Android 12/Google TV, Sony Bravia
armeabi-v7a). Manuelles Toolchain-Build (kein Gradle).
Repo: Habermann76/Rumbland (privat). Package: `com.rumbland`.

## Build & Deploy

- **Build:** `powershell -NoProfile -ExecutionPolicy Bypass -File build.ps1`
  (aapt2 → javac → d8 via @argfile → zip → zipalign → debug sign).
  Classpath: `android.jar;app\libs\aar-x\classes;app\libs\media3-all.jar`.
  d8 MUSS ueber `java -cp d8.jar com.android.tools.r8.D8 @d8.args`
  laufen (cmd-Limit 8191 Zeichen sonst "Zeile zu lang").
- **Install:** `adb -s 192.168.8.120:5555 install -r Rumbland.apk`.
  **FALL: „Failed to prepare session dir" / EACCES auf
  /mnt/expand (defekter/korrupten Expand-Pfad, persistent, kein
  Root):** erst `adb push Rumbland.apk /data/local/tmp/` (mit
  MSYS_NO_PATHCONV=1, sonst wird der Pfad von Git-Bash verkrueppelt),
  dann `adb shell pm install -r -f /data/local/tmp/Rumbland.apk`
  (`-f` = interner Flash, umgeht /mnt/expand komplett).
  **Hinweis:** User hat com.rumbland + com.cumiland per
  `pm move-package` auf den internen Speicher gelegt (Apps starteten
  nicht mehr vom Expand-Volume) — Updates gehen ohnehin dorthin,
  `-f` ist nur fuer den Fall_noetig, dass PM den Expand-Pfad waehlt.
  Danach `am force-stop com.rumbland` + Neustart (sonst alte Version).
- **Start:** `adb shell am start -n com.rumbland/.MainActivity`
- **UI-Inspection:** `uiautomator dump` + `input keyevent` (20=DOWN,
  21=UP, 22=LEFT, 19=RIGHT? — Achtung: 19=UP,20=DOWN,21=LEFT,22=RIGHT,
  23=CENTER/OK, 4=BACK). `input text` nutzt %s fuer Leerzeichen,
  %-Escapes werden NICHT dekodiert ("WWE%20Raw" landet literal!).
- **Logs:** `adb logcat | grep -i rumbland`

## Architektur

- `MainActivity` — Kachel-Menue: Suche, Live, Empfohlen, Kategorien,
  Abos/Following/WatchLater (login), Favoriten, Shorts, Einstellungen,
  Anmelden.
- `SearchActivity` — Sofort-Suche (450ms Debounce) → `media.search`
  Videos + `video_collection.search` Kanaele (Horizontal-Leiste).
  EXTRA "q" startet mit vorgegebenem Begriff (Kategorien-Shortcuts).
- `GridActivity` — generischer Browser, Modi via Intent "mode":
  live, featured, pills, collection, channel, subs, following,
  watchlater, favorites, shorts. Pagination per onScroll (<8 Rest).
  OK = Play; **OK lange druecken (>550ms) = Kontextmenue**
  (Abspielen/Kanal/Folgen/Favorit/WatchLater).
- `PlayerActivity` — `media.details` → Qualitaets-Dialog (mp4
 preferred, HLS fallback) → ExoPlayer. **Auto-Downgrade:** bei
 anhaltendem Buffer-Stub (>12s, nach 2 Tunnel-Retries) senkt
 `qLevel` die Bitraten-Decke (QCAP 2.5M→1.2M→0.6M) via
 DefaultTrackSelector.setMaxVideoBitrate — wirkt bei HLS-ABR/Auto,
 feste mp4-URLs sind einzelne Spuren (kein Effekt). DPAD links/rechts = ±10s,
  CENTER = Play/Pause, BACK = Schluss. **Pause → Action-Bar**
  (Weiter/Kanal/Folgen/Favorit/WatchLater/Zu, grell-gruener Fokus);
  ohne Button-Fokus = Seek, OK/RUNTER = in die Leiste, an den
  Raendern LEFT/RIGHT = ebenfalls Seek.
- `DonateDialog` — Ko-fi-Spenden-Dialog (ko-fi.com/Habermann76,
  QR via api.qrserver.com): bei JEDEM Start nach ~2s, wegklickbar
  (Spaeter/BACK). Port aus Cumiland.
- `LoginActivity` — zwei Wege, BEIDE VERIFIZIERT am TV:
  **Passwort-Login** (`login.php?gus=` Salts → `RumbleHash` →
  `user.login` → `u_s`-Cookie) und **TV-Pairing**
  (`roku.link.code_get`/`code_verify` via **okhttp** —
  HttpURLConnection wird dort soft-geblockt; Code auf
  **rumble.com/pair** eingeben, NICHT /tv!).
- `SettingsActivity` — eine Zeile = eine Aktion (ADHS-tauglich),
  Status als Unterzeile. Proxy-Tunnel an/aus, Rotieren, **Proxy-
  Dropdown** (`pickProxy`: eigene zuerst, dann Free sortiert nach
  Latenz, `ProxyManager.setActive`), **Eigene-Proxies-Eingabe**
  (`editCustomProxies`, paid-faehig mit Auth), Auto-Modus
  (off/proxy/vpn/opal), Auto-Land, OVPN-Profil-Waehler (Dialog,
  Opal-Vorbild), Opal-Status/-Passwort/-Adresse/-Tunnel-Waehler.
  **Gruener Punkt (`Item.dot` → `Brand.GREEN`-Titel) markiert die
  aktive Verbindung** — OVPN via `ovpn.isProfileConnected(uuid)`,
  Opal via `opalUp`/`opalActive` Cache (kein Router-Polling).
- `RumbleApi` — service.php-Client. `call()`=GET, `post()`=Form-Body.
  **GeoBlock-Erkennung:** HTTP 403/451/CF-Challenge →
  `GeoBlockedException` + `lastBlock`; `api=7`-Fallback in
  `videoDetails` (neuere Videos nur als HLS).
- `GeoAuto.ensureTunnel` — bei Geo-Block: Proxy-Tunnel starten
  (VpnService.prepare → Consent nötig beim ersten Mal) + Retry.
- `Lang` — UI-Sprache ("system"/"de"/"en"), Uebersetzungstabelle
  ~150 Strings. ALLE sichtbaren Texte ueber `Lang.t(ctx,"key")`
  (Exception-Klassen: `Lang.t("key")` ohne Context). Auswahl:
  erster Start (MainActivity, einmalig via `lang_set`-Flag) +
  Einstellungen → „Sprache" (A_INFO arg="lang").
- `Store` — SharedPreferences "rumbland": Session, Favoriten (JSON),
  letzte Suchen, `quality` ("ask"=Dialog/jedes Mal, "auto"=adaptive
  ohne Dialog, "1080"/"720"/"480"/"360"=Cap ohne Dialog — mp4-Pfad
  pickCapped(), HLS-Pfad Variant-Match in chooseHls), `buffer_more`
  (Settings „Pufferung: Max" → ExoPlayer DefaultLoadControl
  90s/240s/8s/20s statt Standard — für schlechte Leitungen/VPN),
  `video_fit` (Settings „Videoformat" → onVideoSizeChanged zentriert
  SurfaceView aufs Video-Aspekt, 9:16 = schmale Spalte statt Stretch). `Store.init(ctx)` in jeder
  Activity.onCreate VOR Nutzung.
- `V` — Video-Modell + tolerante Parser (`fromMedia` für
  media.search/details/subscription_feed, `fromCollection` für
  video_collection-Items ohne streams/by).
- `ImageLoader` — LruCache 24MB + 4-Thread-Pool.
- `TvCursor` — Downloader-Mauszeiger (MENU-Taste).
- `OpalManager` — GL.iNet Opal JSON-RPC (sha256-crypt-Login, sid,
  SID_TTL 30s). `ensureDirect()` stoppt den eigenen Proxy-Tunnel vor
  Router-RPCs, `restoreTunnel()` stellt ihn wieder her. Passwoerter
  nur in Prefs `opal_pass`, niemals committen. `collectCandidates`
  sortiert TCP vor UDP (Freifunk!) + Land-Match.
- `Brand` — zentrale Farben (GREEN = Rumble-Grün/Markenfarbe,
  ORANGE = Fokus/Akzent). `TvCursor` in ALLEN Activities
  (`dispatchKeyEvent`-Hook, MENU-Taste = Mauszeiger).
- Portierte Cumiland-Infrastruktur: `ProxyManager` (Free-Proxy-Pool,
  SOCKS5/HTTP, Countries, Custom), `ProxyVpnService` (VpnService →
  TUN → LocalSocksRelay → Remote-Proxy; hev-socks5-tunnel.aar),
  `LocalSocksRelay`, `AutoGeo` (Modi off/proxy/vpn/opal,
  Länder any/us/de/nl/gb/fr), `OvpnManager` (de.blinkt.openvpn
  AIDL unter app/src/de/blinkt/openvpn/api). **VPN routet ALLEN
  Traffic automatisch** — RumbleApi braucht keinen Proxy-Code.

## Rumble-API (service.php?name=<method>)

- `media.search&query=&limit=&offset=` → data.items[] (videos[]
  mit mp4-Qualitäten, by{} = Kanal mit synthetic_id)
- `media.details&id=<fid>` → data mit videos[] + by; **WICHTIG:**
  die mp4-Eintraege der Default-API sind nur ~6MB-Teaser (Ende nach
  Sekunden -> STATE_ENDED -> Player schliesst sich = „startet kein
  Video")! `api=7` liefert den echten HLS-Stream (live-hls-dvr
  Master-Playlist, 360p/720p/1080p-Varianten). videoDetails() holt
  api=7 IMMER und ersetzt videos[] sobald HLS drin ist; mp4 nur
  Fallback wenn api=7 nichts liefert.
- `video_collection.videos&id=<_c…|_u…|_synthetic>&limit=&offset=`
  → Kanal-/User-Videos (items leichtgewichtig: id=fid, permalink_id,
  KEIN by, KEIN streams → per media.details nachladen)
- `video_collection.live&front=live&limit=&offset=` → Live-Items
- `video_collection.featured` → data.items[] = KANÄLE (id=_c…,
  type=channel, followed-Flag)
- `video_collection.search&query=` → Kanaele/Collections
  (id=_c…/_u…, slug, type)
- `video_collection.pills` → data.collections[] (NUMERISCHE ids —
  site-collections sind per video_collection.videos NICHT abrufbar!
  → als Such-Shortcuts nutzen)
- `video_collection.pills&with_videos=1` → collections[] mit
  videos[] (~7 je Collection, fid+thumbnail+by, KEINE streams) —
  EMPFOHLEN-Quelle (featured() selbst liefert nur Kanaele!)
- `video_collection.meta&id=<collId>` → slug/type/name/followed —
  für Folgen-Button auf Kanal-Seiten
- `video_collection.following`, `/-api/user/following-feed` —
  Following-Feeds (offizielle App nutzt sie)
- `category.list` → data.items[] mit slug; `category.videos` liefert
  aktuell IMMER leer (Parameter-Problem, ungelöst)
- `shorts.feed`, `search.autocomplete`
- **Cookie-Jar PFLICHT:** Rumble setzt `__cf_bm` (Cloudflare) bei
  jeder Response; ohne Ruecksenden kommen Auth-Calls (get_salts,
  login, code_get) als 400 "invalid username or password" oder
  "Can't generate code". RumbleApi.cookies mappt alle Set-Cookie,
  loggedIn() nur noch session-Feld. Login-End-to-End verifiziert:
  get_salts→RumbleHash(PW md5ex-identisch!)→user.login→u_s Cookie.
  Salts sind EINMALIG — nach Fehlversuch neue Salts holen!
- Auth: **service.php verlangt App-UA** ("Rumble/2.12.1") —
  Browser-UA ⇒ 400 "invalid username or password" (Bot-Schutz,
  irreführende Meldung). RumbleApi.UA ist korrekt.
- **TLS-/Header-Fingerprint-Blocking (WICHTIG):** Rumble blockt
  Auth-Endpoints je nach Client-Stack selektiv:
  - `user.get_salts` (service.php POST) → `{"salts":false}` auf
    Android HttpURLConnection/Conscrypt — **IMMER** `login.php?gus=`
    (GET, rohes Salts-Array) nutzen; get_salts nur Fallback.
    `salts:false` heisst auch: leeres username-Param!
  - `roku.link.code_get`/`code_verify` → „Can't generate code" auf
    HttpURLConnection → **okhttp 3.12.13 + okio 1.17.2** (jars in
    app/libs, in build.ps1 classpath+d8) via `RumbleApi.okPost()`.
  - `user.login` (service.php POST) funktioniert auf BEIDEN Stacks.
  - PC-Referenz: curl(Schannel)/Java(JSSE) bekommen Salts sofort,
    python-requests(OpenSSL) durchgaengig 400 — nicht auf
    Cookies schieben, es ist der Client-Fingerprint.
  - `Accept-Encoding: gzip` + transparentes Dekomprimieren ist in
    rawCall/fetchSaltsLoginPhp eingebaut (okhttp-Header-Paritaet).
- Login (offizielle APK com.rumble.battles, jadx-decompiliert):
  - **TV-Pairing (VERIFIZIERT):** `roku.link.code_get` (form
    deviceID=<android_id>) → data.regCode, retryInterval=5s,
    retryDuration=600s; Code-Eingabe auf **rumble.com/pair**
    (NICHT /tv — 404!); Poll `roku.link.code_verify` (form regCode)
    → data.status "incomplete"/"success"/"failure"; Session als
    **Set-Cookie u_s**. code_get NUR via okPost (siehe oben).
  - Password: `login.php?gus=<username>` (GET → Salts-Array,
    IMMEBAR auch ohne Cookies) + `user.login` POST
    (username + password_hashes=RumbleHash) → u_s Cookie.
    `user.2fa.first_step` optional, Fehler toleriert.
    Salts sind EINMALIG — nach Fehlversuch neue holen.
    `login.php` POST (app_relogin etc.) Body-Felder nicht
    rekonstruiert — nicht noetig.
  - Google-SSO: `auth/api/magic-login?token=` — Token-Herkunft
    (Google Sign-In → Rumble-Tausch) nicht rekonstruiert;
    Pairing deckt Google-Account-Nutzer ab.
- `user.subscribe` → Query `api=2`, Form: slug/type(channel|user)/
  action(subscribe|unsubscribe); slug = URL-Segment (/c/X → X)
- `playlist.add_video`/`delete_video` → playlist_id=watch-later,
  video_id=<fid>; `playlist.get&playlist_id=watch-later` (ungetestet)
- `user.subscription_feed&api=7&limit&offset&options=video.full`
- `user.following_list` (401 ohne Login) → data.items[] mit
  `{id:<nackte Zahl>, name, description, thumb, type:"channel"|"user",
  following}` — KEIN slug/url/synthetic_id. Collection-Id muss als
  `_c<id>` gebildet werden (Parser in GridActivity "following" macht
  das; `video_collection.videos&id=<nackte Zahl>` → „Video collection
  not found"!). User-Typ evtl. `_u…`-Scheme, ungetestet.
- **KEIN Cloudflare auf service.php** — Kodi-Addon Scraped HTML,
  wir nicht. Website rumble.com hat CF-Challenge → WebScrape
  aktuell NICHT implementiert (Streams gibt's eh nur via API).

## Bekannte Fallen / Offene Punkte

- `category.videos` liefert leer — Kategorie-Browse evtl. über
  WebScrape oder andere Endpoint-Variante nachrüsten.
- `playlist.get` für Watch-Later-Liste ungetestet (Kodi scrapped
  HTML /playlists/watch-later — ggf. HTML-Fallback nötig).
- ~~`user.following_list` Response-Shape unbekannt~~ — geklaert
  (siehe API-Sektion): nackte numerische IDs, `_c<id>` noetig.
- Login/Subscribe/Playlist nur mit echtem Account getestetbar.
- **OVPN-API-Falle:** `de.blinkt.openvpn.api.ConfirmDialog` braucht
  `getCallingPackage()` — NUR via `startActivityForResult`
  (`OvpnManager.REQ_API`=99) starten, `startActivity` ⇒ Dialog
  finished sofort (sah aus wie „App öffnet sich nicht").
- Google-Login: nicht direkt, aber TV-Pairing auf rumble.com/tv
  nutzt die Website-Session → Google-Account-Login abgedeckt.
- Offizielle Rumble-App = `com.rumble.battles` v2.12.1 (Phone-App,
  16:9-verzerrt auf ATV — nicht als UI-Vorbild nutzbar, aber per
  jadx analysiert: LoginApi/RumbleSSOLoginApi/DTOs).
  Download via APKPure XAPK → BrowserOS neo (CF-Bypass).
- Offizielle Rumble-APK ist Phone-only (16:9-Verzerrung auf ATV) —
  nicht als Referenz nutzbar.
- Video ohne streams: `is_processing` oder nur-HLS — api=7-Fallback
  in videoDetails abgedeckt; Player zeigt Fehler + retry.
- `UpdateChecker`/`UpdateProvider` — Self-Update via GitHub-Releases:
  Check beim App-Start (5s, einmalig pro Prozess, nur Dialog bei
  neuem Tag) + Einstellungen → „Update pruefen". APK-Download in
  cacheDir, Install via eigenem ContentProvider (kein androidx
  FileProvider noetig) + REQUEST_INSTALL_PACKAGES; fehlt die
  Unknown-Sources-Erlaubnis → Settings-Intent. Repo muss public
  sein (api.github.com/releases/latest ohne Auth).
