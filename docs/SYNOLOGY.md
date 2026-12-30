# Sync-Server auf der Synology (nur LAN)

Für eine Synology mit amd64-Prozessor, DSM 7.2 und **Container Manager**. Die Dateien
liegen in [`deploy/synology/`](../deploy/synology). Es laufen vier Container: der
Termoso-Server, PostgreSQL, Redis und RustFS (Speicher für verschlüsselte
Sitzungsprotokolle).

## 1. Server-Image holen

1. Auf GitHub unter **Releases** beim neuesten Release
   `termoso-server-<Version>-amd64.tar.gz` laden.
2. Container Manager → **Image** → **Aktion** → **Importieren** → *Aus Datei
   hinzufügen* → die Datei wählen. Danach gibt es das Image `termoso-server:fork`
   (zusätzlich mit der Versionsnummer als Tag).

Für einen Teststand ohne Release: **Actions → Fork build**, Artefakt
`termoso-server-amd64` (14 Tage verfügbar). Darin liegt `termoso-server-amd64.tar`.

PostgreSQL, Redis und RustFS lädt Container Manager beim ersten Start selbst.
Server und Apps sollten aus demselben Stand stammen: der Server lehnt ältere
App-Versionen ab.

## 2. Ordner und Dateien

1. In File Station den Ordner `docker/termoso` anlegen.
2. `deploy/synology/docker-compose.yml` dort hochladen.
3. `deploy/synology/.env.example` am PC ausfüllen, als `.env` speichern und in
   denselben Ordner hochladen. Falls File Station die Datei danach nicht anzeigt:
   versteckte Dateien sind nur ausgeblendet.

Werte für die `.env`:

- `NAS_IP`: die LAN-Adresse der Synology. Sie muss fest sein (im Router reservieren).
- `TERMOSO_ADMIN_EMAILS`: deine E-Mail-Adresse.
- Die drei Geheimnisse erzeugst du selbst, zum Beispiel in PowerShell:

```powershell
function zufall { $b = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); ,$b }
[Convert]::ToBase64String((zufall))            # TERMOSO_MASTER_KEY
-join (zufall | ForEach-Object { $_.ToString('x2') })   # POSTGRES_PASSWORD
-join (zufall | ForEach-Object { $_.ToString('x2') })   # RUSTFS_SECRET_KEY
```

Bewahre eine Kopie der `.env` sicher auf (zum Beispiel im Passwortmanager). Ohne
`TERMOSO_MASTER_KEY` ist eine gesicherte Datenbank nicht mehr nutzbar.

## 3. Projekt starten

1. Container Manager → **Projekt** → **Erstellen**.
2. Name `termoso`, Pfad `docker/termoso`, Quelle: die vorhandene
   `docker-compose.yml` verwenden.
3. Die Web-Portal-Einrichtung überspringen und das Projekt starten.

Nach ein bis zwei Minuten sind alle vier Container grün. Prüfen am PC:
`http://NAS_IP:8080/readyz` muss `ready` anzeigen.

Falls die DSM-Firewall aktiv ist: die Ports 8080 und 9000 nur für dein LAN
freigeben. **Im Router keine Portweiterleitung einrichten.**

## 4. Apps verbinden

In der Windows- und Android-App beim Anmelden als Server-URL `http://NAS_IP:8080`
eintragen (auf `http://` achten, ein vorbelegtes `https://` ersetzen) und ein Konto
erstellen. Das erste Konto ist der
Besitzer. Notiere die angezeigten 24 Wiederherstellungswörter: ohne SMTP gibt es
keine E-Mails vom Server.

## HTTP oder HTTPS

Beide Apps akzeptieren `http://`. Dabei gilt:

- Passwort und Tresorinhalte bleiben geschützt (OPAQUE und
  Ende-zu-Ende-Verschlüsselung in der App).
- Sitzungstoken und Verwaltungsdaten gehen **unverschlüsselt** durch dein LAN. Wer
  dort mitliest, kann deine Sitzung übernehmen und Daten löschen, aber den Tresor
  nicht entschlüsseln.
- Die **Web-Oberfläche** im Browser funktioniert über `http://` mit einer IP nicht
  zuverlässig (Anmelden braucht HTTPS). Die Apps sind davon nicht betroffen. Für
  gelegentliche Verwaltung reicht ein SSH-Tunnel zur Synology
  (`ssh -L 8080:NAS_IP:8080 benutzer@NAS_IP`, dann `http://localhost:8080`).

**Selbst signierte Zertifikate und eine eigene CA funktionieren nicht:** die Apps
vertrauen nur öffentlichen Zertifizierungsstellen.

### HTTPS einschalten (optional)

1. Zwei Namen mit öffentlich gültigem Zertifikat besorgen, zum Beispiel über
   Synology DDNS (DSM → Externer Zugriff → DDNS, Let's-Encrypt-Zertifikat) oder eine
   eigene Domain. Die Namen müssen in deinem LAN auf die Synology zeigen (lokaler
   DNS-Eintrag im Router).
2. DSM → Anmeldeportal → Erweitert → **Reverse Proxy**: je eine Regel
   `https://NAME1` → `http://NAS_IP:8080` und `https://NAME2` → `http://NAS_IP:9000`.
   Bei der ersten unter *Benutzerdefinierte Kopfzeile* die Vorlage **WebSocket**
   hinzufügen.
3. Das Zertifikat unter Systemsteuerung → Sicherheit → Zertifikat beiden Regeln
   zuweisen.
4. In der `.env` die drei HTTPS-Zeilen einkommentieren, mit deinen Namen füllen und
   das Projekt neu erstellen.

Solange `TERMOSO_TRUST_PROXY=true` gesetzt ist, sollte niemand Port 8080 direkt
nutzen; sperre ihn dann in der Firewall für andere Geräte.

## Sichern und aktualisieren

Die Daten liegen in Docker-Volumes, die Hyper Backup nicht automatisch erfasst.
Lege im Aufgabenplaner eine tägliche Aufgabe (Benutzer `root`) an und sichere den
Ordner `docker/termoso` mit Hyper Backup:

```sh
cd /volume1/docker/termoso && docker exec termoso-postgres-1 pg_dump -U termoso -Fc termoso > backup.tmp && mv backup.tmp termoso.dump
```

Sitzungsprotokolle (Volume `termoso_rustfs`) sind darin nicht enthalten.

Update: neues Image importieren (ersetzt `termoso-server:fork`), dann im
Projekt **Aktion → Stoppen** und **Erstellen**. Vorher einmal sichern.
