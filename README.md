# Rumbland
<!-- bilingual-overview -->
> 🇬🇧 **Full English version:** [README_EN.md](README_EN.md)


> 🇩🇪 **Deutsch & 🇬🇧 English**
>
> 🇩🇪 **Rumbland** ist ein eigenständiger Rumble-Client für Android TV — gebaut, weil die offizielle App auf dem Fernseher ungefähr so nutzbar war wie eine Fernbedienung ohne Batterien. Entstanden beim Wrestling-Schauen mit einer guten Freundin, gewachsen zu einer echten TV-App.
>
> 🇬🇧 **Rumbland** is a standalone Rumble client for Android TV — built because the official app on a TV was about as usable as a remote without batteries. It started as a way to watch wrestling with a good friend and grew into a proper TV app.
>
> 🇩🇪 **Vorteile auf einen Blick:** ✅ D-Pad-/Fokus-Navigation für die Fernbedienung · ✅ Login per Benutzername+Passwort *oder* Pairing-Code (kein Tippen auf dem TV!) · ✅ Folgen, Favoriten & Watch Later · ✅ ExoPlayer mit adaptiver Qualität — misst die Leitung und senkt bei schwachem Netz selbst die Stufe, statt zu ruckeln · ✅ Proxy-/VPN-/Router-Tunnel gegen GeoBlocks, Hochformat (Shorts) korrekt statt gestreckt · ✅ Self-Update direkt aus der App.
>
> 🇬🇧 **Benefits at a glance:** ✅ Remote-friendly focus navigation · ✅ Login with username+password *or* pairing code (no typing on TV!) · ✅ Follow, favourites & watch later · ✅ ExoPlayer with adaptive quality — it measures your connection and steps down itself instead of stuttering · ✅ Proxy/VPN/router tunnel against geo-blocks, portrait videos shown correctly instead of stretched · ✅ Self-update straight from inside the app.
>
> 💛 *Kostenlos & Donationware — ein Kaffee auf [Ko-fi](https://ko-fi.com/Habermann76) hält die Iteration am Laufen.*


Ein kleiner, eigenständiger **Rumble-Client für Android TV** —
gebaut, weil die offizielle App auf dem Fernseher nicht tragbar war.

![Ko-fi](https://ko-fi.com/img/githubbutton_sm.svg)
[Unterstützen auf Ko-fi](https://ko-fi.com/Habermann76)

## Warum es die App gibt

Eigentlich habe ich Rumbland gebaut, um mit einer guten Freundin
Wrestling zu schauen. Dabei habe ich auf Rumble so viel Interessantes
entdeckt, dass ein richtiger Client her musste — mit Fokus-Navigation,
Follow-Buttons und allem, was ein TV-Interface braucht.

Die App ist in meiner Freizeit entstanden — „Vibe Coding" macht zwar
Spaß, kostet aber auch etwas. Wenn Herbert und die kostenlosen
API-Keys nicht mehr reichen, hilft ein kleiner Beitrag auf Ko-fi:
für mehr Kaffee und L-Theanin.

## Features

- **Browsen:** Live, Empfohlen (echte Videos aus den
  Kategorie-Pills), Kategorien, Suche mit Sofort-Ergebnissen,
  Kanal-Seiten, Shorts
- **Login (zwei Wege, beide verifiziert):**
  - Benutzername + Passwort (Rumble-Hash-Login)
  - **Pairing-Code** — Code auf [rumble.com/pair](https://rumble.com/pair)
    eingeben, kein Tippen auf dem TV nötig (Google-Account am PC
    funktioniert dort direkt)
- **Folgen:** sichtbarer Folgen-Button auf Kanal-Seiten +
  Kontextmenü (OK lange drücken), „Folge ich"-Übersicht
- **Player:** ExoPlayer mit HLS-Qualitätswahl, **adaptive
  Qualität** (Leitungs-Messung beim Start + Auto-Downgrade bei
  schwacher Verbindung), Puffer-Anzeige, GeoBlock-Auto-Tunnel,
  **Pause-Aktionsleiste** (Kanal / Folgen / Favorit / Watch Later)
- **Videoformat:** Hochformat-Videos (Shorts, 9:16) korrekt
  proportioniert statt gestreckt — einstellbar
- **Netzwerk:** Proxy-Tunnel, OpenVPN-Profile (OpenVPN-App),
  GL.iNet-Opal-Router-Steuerung, Auto-Modus (off/Proxy/VPN/Opal)
- **Einstellungen:** globale Videoqualität (fragen / Auto /
  1080p–360p), Pufferung Normal/Max für schwache Leitungen,
  Proxy-Wahl inkl. eigener/Paid-Einträge, Opal-Tunnel-Wahl
- **Update-System:** automatischer Check gegen GitHub-Releases beim
  Start + Button in den Einstellungen — Download und Installation
  direkt aus der App
- **Spenden-Dialog** beim Start (wegklickbar)

## Was ist neu in 0.1.8

- **Self-Update:** Die App prüft beim Start automatisch das neueste
  GitHub-Release — ist eine neue Version da, erscheint ein Dialog
  mit „Herunterladen & Installieren". Die APK wird direkt in der App
  geladen und über den System-Installer installiert (einmalig ist
  „Unbekannte Apps installieren" zu erlauben). Der gleiche Check ist
  jederzeit manuell über Einstellungen → „Update pruefen" möglich;
  dort erscheint auch die Meldung „du bist aktuell", wenn nichts
  Neues vorliegt. Kein Umweg über Browser oder Datei-Manager mehr.

## Was ist neu in 0.1.7

- **Globale Videoqualität:** neue Einstellung „Videoqualitaet"
  — „Jedes Mal fragen" (bisheriger Dialog), „Auto (adaptive)"
  oder feste Stufen 1080p/720p/480p/360p als Obergrenze. Wer den
  Dialog satt hat, legt die Qualität einmal global fest.
- **Leitungs-Messung beim Start:** im Auto-Modus misst die App
  parallel zum Laden der Videodaten die reale Verbindung
  (~400KB durch den aktiven Proxy/VPN-Tunnel, max 5s) und startet
  direkt auf der passenden Qualitätsstufe — ≥6Mbit volle Qualität,
  darunter schrittweise reduzierte Obergrenzen.
- **Auto-Downgrade bei schwacher Leitung:** puffert ein Video
  trotz Tunnel-Retries weiter (>12s), senkt der Player die
  Bitraten-Decke schrittweise (2,5M → 1,2M → 0,6M) und startet
  dieselbe URL neu — HLS-ABR zieht die niedrigere Variante.
  Statusanzeige: „Leitung schwach - Qualitaet wird gesenkt...".
  Pro Video zurückgesetzt, wirkt nur bei Auto (feste Wahlen sind
  eh Einzelspuren).

## Was ist neu in 0.1.6

- **„Folge ich" repariert:** Gefollowte Kanäle liessen sich nicht
  öffnen („Video collection not found") — die API liefert dort
  nackte Zahlen-IDs, die korrekte Collection-ID lautet `_c<id>`.
  Parser bildet das jetzt automatisch.
- **Videos starten wirklich ab:** `media.details` lieferte für
  Videos nur ~6-MB-Teaser-mp4s — der Player „spielte" die in
  Sekunden ab und schloss sich. Jetzt wird der echte
  **HLS-Stream** (`api=7`, 360p/720p/1080p-Varianten) bevorzugt;
  mp4 bleibt nur Fallback. Der Qualitätsdialog zeigt die HLS-Stufen.
- **Videoformat einstellbar:** Hochformat-Videos (Shorts, 9:16)
  werden nicht mehr auf 16:9 gestreckt — neue Einstellung
  „Videoformat: Anpassen (Shorts korrekt)" zeigt sie als schmale,
  korrekt proportionierte Spalte; „Fullscreen (gestreckt)" stellt
  das alte Verhalten wieder her.
- **Pufferung für schlechte Leitungen:** neue Einstellung
  „Pufferung: Max - schlechte Leitung" aktiviert einen grossen
  ExoPlayer-Puffer (90s–4min, laengeres Vorpuffern) — weniger
  Ruckler bei freiem WLAN/VPN, etwas laengere Startzeit.

## Installation

Debug-APK: `Rumbland.apk` im Repo-Root (Release-Assets zusätzlich).
Auf dem TV: `adb install -r Rumbland.apk`, danach App neu starten.

## Technik

- Reines Java-Android (kein Gradle), manueller Toolchain-Build
  (`build.ps1`: aapt2 → javac → d8 → zipalign → sign)
- `RumbleApi` — service.php-Client mit Cookie-Jar (`__cf_bm`-Handling),
  GeoBlock-Erkennung, okhttp-Pfad für auth-kritische Calls
- Reverse-Engineering-Stand und API-Details in [`AGENTS.md`](AGENTS.md)

## Ko-fi

Die App ist kostenlos. Wenn sie dir gefällt:
**[ko-fi.com/Habermann76](https://ko-fi.com/Habermann76)** —
für Kaffee, L-Theanin und die nächste Iteration.
