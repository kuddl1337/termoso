# Fork: Stand und Entscheidungen

Fork von [termoso/termoso](https://github.com/termoso/termoso) (AGPL-3.0) für eigene
Windows- und Android-Geräte. Der Sync-Server läuft auf einer Synology, nur im LAN.

## Umfang

- Nur Server (amd64), Windows x64 und Android arm64. Kein iOS, macOS, Linux-Desktop.
- Nah am Original bleiben.
- Updates später: Android über Obtainium, Windows über den Updater mit eigener Adresse.

## Entscheidungen

| Datum | Entscheidung |
|---|---|
| 2026-12-25 | Neuer Workflow `fork-build.yml` für Server-Image und Windows-Installer, nur als Artefakte. |
| 2026-12-25 | Test-APK kommt aus dem vorhandenen `android`-Job in `ci.yml` (Debug-Build, arm64). |
| 2026-12-25 | `ci.yml`: macOS-, iOS- und Docker-Jobs entfernt (kein Upload nach ghcr.io mehr). Tests bleiben. |
| 2026-12-25 | `release.yml` läuft nur noch im Original (`termoso/termoso`). |
| 2026-12-25 | Bridge- und Backup-Image werden nicht gebaut. |
| 2026-12-25 | Sicherheitsupdates der Abhängigkeiten in eigenem PR nach dem Test-Build. |
| 2026-12-25 | Synology: eigene Compose-Datei in `deploy/synology/`, HTTP im LAN als Standard, HTTPS optional über den DSM-Reverse-Proxy. |

## Stand

Schritt 1 (Test-Build) ohne eigene Signatur und ohne Veröffentlichung.

## Sync-Server

Anleitung: [SYNOLOGY.md](SYNOLOGY.md). Die Apps akzeptieren `http://` und `https://`;
HTTPS nur mit öffentlich vertrautem Zertifikat (`webpki-roots`, keine eigene CA).

## Test-Artefakte

Actions → Lauf des Pull Requests → Artifacts:

| Artefakt | Quelle | Hinweis |
|---|---|---|
| `termoso-windows-x64-installer` | Fork build | Unsigniert, SmartScreen warnt. |
| `termoso-android-debug` | CI | Wegwerf-Schlüssel pro Lauf: vor jedem Update deinstallieren. |
| `termoso-server-amd64` | Fork build | `docker load -i termoso-server-amd64.tar` |

## Offen

- Updater zeigt noch auf das Original (Adresse und öffentlicher Schlüssel in
  `apps/desktop/src-tauri/tauri.conf.json`). In Test-Builds keine Updates installieren.
- Die Windows-App hat dieselbe Kennung wie das Original und kann es überschreiben.
- Eigene Signaturschlüssel (Android, Updater) erzeugt und sichert der Besitzer selbst.
- `cargo deny` meldet noch `curve25519-dalek` 4.1.3 (RUSTSEC-2026-0620, nur bei
  Nightly-Builds mit AVX-512 betroffen; wir bauen mit Stable) und `chrono` als nicht
  mehr gepflegt (RUSTSEC-2026-0543). Beides braucht Änderungen im Original oder einen
  Eintrag in `deny.toml`.
