# Fork: Stand und Entscheidungen

Fork von [termoso/termoso](https://github.com/termoso/termoso) (AGPL-3.0) für eigene
Windows- und Android-Geräte. Der Sync-Server läuft auf einer Synology, nur im LAN.

## Umfang

- Nur Server (amd64), Windows x64 und Android arm64. Kein iOS, macOS, Linux-Desktop.
- Nah am Original bleiben.
- Updates über GitHub-Releases dieses Forks: Android über den Updater in der App,
  Windows über den vorhandenen Updater mit eigener Adresse.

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
| 2026-12-25 | Windows und Android: keine „Termoso Cloud“ mehr, nur noch die eigene Server-URL. Die Adresse steht nicht im Code, sie wird bei der Anmeldung eingegeben. |
| 2026-12-25 | Links in den Apps (Quellcode, Doku, Downloads) zeigen auf den Fork, mit Hinweis „geänderter Fork von termoso/termoso“. |
| 2026-12-25 | Updater abgeschaltet (`UPDATES_ENABLED` in `update.rs`), Adresse ist ein Platzhalter. Signaturprüfung unverändert. |
| 2026-12-25 | Windows-App mit eigener Kennung (vom Besitzer gewählt): `tauri.windows.conf.json` (Name „Termoso Fork“), eigener Profilordner und Schlüsselbund-Eintrag `termoso-fork`. Daten des Originals werden nicht übernommen. |
| 2026-12-25 | Android App Links zeigen auf den Platzhalter `termoso.invalid` (im LAN nicht nutzbar). |
| 2026-12-26 | Android zeigt ohne eigene Auswahl den persönlichen Tresor (wie der Desktop) statt des lokalen, sonst wirkten Hosts anderer Geräte nach der Anmeldung verschwunden. CI führt dafür die Android-Unit-Tests aus. Sync Windows ↔ Android ist damit bestätigt (Tresor von Hand gewählt). |
| 2026-12-26 | Android: Updater in der App statt Obtainium (noch abgeschaltet). `versionCode` = `MMmmpp` × 100 + Fork-Nummer (`-Ptermoso.forkBuild`). |
| 2026-12-26 | Eigenes Logo (Entwurf „Prompt“) für Windows und Android statt des Termoso-Zeichens. |
| 2026-12-26 | Signierte Releases über `fork-release.yml`, Secrets in der geschützten Umgebung `release`, Ergebnis ist immer ein Entwurf. Version immer `X.Y.Z-fork.N`. |
| 2026-12-30 | Releases werden nach bestandener automatischer Prüfung selbst veröffentlicht (Wunsch des Besitzers). |
| 2026-12-26 | Beide Updater eingeschaltet, mit eigenem Schlüssel und den Releases dieses Forks als Quelle. |
| 2026-12-26 | Hacker-Look: Oberfläche beider Apps in den Farben des Terminal-Themes „Hacker Green“, nur über die Farb-Tokens. „Dynamic colors“ (Android) ist standardmäßig aus. Logo: „>_“ vor einem dunkelgrünen T (vom Besitzer gewählt). |
| 2026-12-30 | Android verbindet eine mit `exit` beendete Shell bei Netzwechsel nicht mehr neu (PR #29). |
| 2026-12-30 | Release-Notizen und Update-Dialog listen die Änderungen seit dem letzten Release. Das Server-Image hat zusätzlich den festen Tag `termoso-server:fork`. |
| 2026-12-30 | Deutsche Übersetzung (per du) für Windows und Android: `apps/desktop/src/i18n/de.json` und `values-de/strings.xml`. Die Web-Oberfläche bleibt ohne Deutsch. Nach Übernahmen aus dem Original erscheinen neue Desktop-Texte englisch, bis sie in `de.json` stehen; fehlende Android-Texte meldet der Lint in der CI als Fehler. |

## Releases

Workflow `fork-release.yml` (nur von Hand, nur `main`): Windows x64, Android arm64 und
Server amd64. Die Builds laufen ohne Secrets. Der letzte Job signiert in der geschützten
Umgebung `release` (mit Freigabe durch den Besitzer, solange dort Pflicht-Prüfer eingetragen sind), prüft beide Signaturen gegen die
eingecheckten öffentlichen Werte und legt einen Entwurf an. Danach prüft
`scripts/verify-fork-release.sh` die hochgeladenen Dateien (Version, Signaturen,
`latest.json`, Prüfsummen) und veröffentlicht nur bei bestandener Prüfung, sonst bleibt
der Entwurf liegen und der Lauf ist rot.

Einmalig:

1. Schlüssel selbst erzeugen und an zwei Orten sichern.
2. Unter Settings → Environments die Umgebung `release` anlegen: Required reviewers =
   Besitzer, „Prevent self-review“ aus, Deployment branches nur `main`.
3. Dort (nicht als Repository-Secrets) eintragen: `ANDROID_KEYSTORE_BASE64`,
   `ANDROID_KEYSTORE_PASSWORD` (Alias `termoso`), `TAURI_SIGNING_PRIVATE_KEY`,
   `TAURI_SIGNING_PRIVATE_KEY_PASSWORD`.
4. Per PR die öffentlichen Werte einchecken: `apps/android/release-cert.sha256`
   (SHA-256 des Zertifikats) und `plugins.updater.pubkey` in `tauri.conf.json`
   (Schlüssel-ID `C7DA13BE3DB22E19`). Ohne die Werte bricht der Workflow ab.

Je Release: Actions → Fork release → Run workflow mit Fork-Nummer N (den Start darf
Claude übernehmen). Verlangt die Umgebung `release` eine Freigabe, klickt sie der
Besitzer, vorher den Commit des Laufs prüfen. Ohne Pflicht-Prüfer läuft alles bis zur
Veröffentlichung ohne Klick. Dann signiert und veröffentlicht jeder Start von `main`
ungeprüft durch einen Menschen.

Version `X.Y.Z-fork.N`, Tag `vX.Y.Z-fork.N`. **Jedes** Release bekommt eine Nummer N ≥ 1,
denn nach SemVer ist `X.Y.Z-fork.N` älter als `X.Y.Z`. Die Nummer wird je
Original-Version hochgezählt.

Das Windows-Installationsprogramm hat kein Codezertifikat: SmartScreen kann beim
Installieren warnen.

## Android-Updater

Code in `apps/android/app/src/main/kotlin/com/termoso/android/update/`. Er fragt das neueste
Release (keine Entwürfe oder Vorabversionen) dieses Forks ab: auf Knopfdruck unter
Einstellungen und beim App-Start (Schalter, standardmäßig an, höchstens einmal am Tag,
Fehler bleiben still). Geladen wird erst nach Antippen im Dialog. Vor dem Installieren prüft er SHA-256 (von GitHub), Paketname, höheren
`versionCode` und gleiches Signaturzertifikat; installiert wird über den Android-Dialog.

Ein passendes Release hat:

- Tag `vX.Y.Z` oder `vX.Y.Z-fork.N` (N = `termoso.forkBuild`),
- eine APK mit Namen `termoso-<Version>-arm64-v8a.apk`, signiert mit dem eigenen Schlüssel.

`fork-release.yml` legt dazu `latest.json` für Windows ins selbe Release. Adresse für den
Windows-Updater:
`https://github.com/kuddl1337/termoso/releases/latest/download/latest.json`.
Die Signatur enthält die Version, `requireSignedVersion` ist gesetzt.

## Stand

Erstes signiertes Release `v0.12.1-fork.1` am 2026-12-26 veröffentlicht (Commit `d69df4b`):
Windows x64, Android arm64, Server amd64 und `latest.json`. Beide Updater sind eingeschaltet.

30.12.2026: Doppelklick auf einen Host (Windows) repariert. Der erste Klick öffnet das
Seitenfenster, wodurch die Liste umbricht; der zweite traf einen anderen Host. Jetzt
gehört der zweite Klick immer zum zuerst geklickten Host und verbindet dorthin
(`apps/desktop/src/hosts/doubleClick.ts`). Testen mit dem nächsten Release.

## Sync-Server

Anleitung: [SYNOLOGY.md](SYNOLOGY.md). Die Apps akzeptieren `http://` und `https://`;
HTTPS nur mit öffentlich vertrautem Zertifikat (`webpki-roots`, keine eigene CA).

Stand 2026-12-26: läuft auf der Synology DS923+. `api`, PostgreSQL, Redis und RustFS
sind healthy, `/readyz` meldet `ready`, Version 0.12.1, Image aus dem Fork-Build von
Commit `72fa53e`. HTTPS mit Let's-Encrypt-Zertifikat, erreichbar nur im Heimnetz und
per VPN, `TERMOSO_TRUST_PROXY=true`. RustFS 1.0.0 läuft auf dem DSM-Kernel 4.4.

Abweichungen von `deploy/synology/` und der Anleitung (die Vorlage bleibt unverändert):

- Deployment über Dockhand statt Container Manager.
- Traefik statt DSM-Reverse-Proxy.
- Keine Host-Ports, `NAS_IP` entfällt. `api` und `rustfs` haben feste Adressen in einem
  externen macvlan-Netz, Direktzugriff ist per Firewall gesperrt.

Geprüft (laut Besitzer, 2026-12-26): Windows- und Android-App sind verbunden, der Sync
funktioniert, auch über WireGuard. Die `pg_dump`-Sicherung ist eingerichtet.

Offen am Server:

- Sitzungsprotokolle (Volume `termoso_rustfs`) sind ungesichert.
- Update: neues Image mit `docker load` importieren und in Dockhand neu deployen.
  Server und Apps sollten aus demselben Stand stammen.

## Test-Artefakte

Actions → Lauf des Pull Requests → Artifacts:

| Artefakt | Quelle | Hinweis |
|---|---|---|
| `termoso-windows-x64-installer` | Fork build | Unsigniert, SmartScreen warnt. |
| `termoso-android-debug` | CI | Wegwerf-Schlüssel pro Lauf: vor jedem Update deinstallieren. |
| `termoso-server-amd64` | Fork build | `docker load -i termoso-server-amd64.tar` |

## Sicherheitsmeldungen

- Dependabot (`.github/dependabot.yml`): nur Sicherheitskorrekturen. Normale
  Updates sind abgeschaltet und kommen mit dem Original (26.12.2026).
- Voraussetzung in den Repo-Einstellungen: Dependency graph, Dependabot alerts,
  security updates und (bei Forks extra) version updates.
- Montags prüft Claude Meldungen und Dependabot-PRs und startet den
  Workflow „Upstream check“ für Neues im Original. Gemeldet werden nur neue Funde.
- Dependabot-PRs darf Claude nach Prüfung und grüner CI mergen (Freigabe 26.12.2026).
- Nicht abgedeckt: Schwachstellen in den Basis-Images selbst. Updates im Original
  `termoso/termoso` meldet Dependabot nicht (dafür der Check oben).

Bewertung der Meldungen vom 26.12.2026 (Alerts 1–15):

- `bcprov`, `bcpkix`, `jose4j`, `jdom2`, `commons-lang3`, `httpclient`: nur auf dem
  Build-Classpath des Android-Gradle-Plugins, nicht in der APK.
- `glib`: nur Linux-Desktop, wird nicht gebaut. `russh` 0.65.0: nur `fuzz/`
  (Update: Dependabot-PR #19). `rsa` in `fuzz/` (#20) baut nicht, solange der Server
  `rsa` 0.9 nutzt.
- `rsa`: Server (0.9.10, über `openidconnect`; private Operationen laufen laut
  `deny.toml` in AWS-LC) und Apps (0.10.0-rc.18, fest von `russh` 0.65 verlangt).
  Behebung erst mit neuerem `russh`/`openidconnect`, abwarten auf das Original.

30.12.2026: `cargo deny` meldete `zbus`/`zvariant` (RUSTSEC-2026-0724, -0740, -0741,
nur Linux-Desktop) und die zurückgezogene Version `field-offset` 0.3.6. Behoben durch
Patch-Updates im `Cargo.lock`. Ebenso `minimatch`
(GHSA-p9q2-3w37-w9wr, nur Build-Werkzeug) in beiden `package-lock.json`.

## Offen

- Updater unter echten Bedingungen testen: mit dem nächsten Release auf Windows und
  Android von `0.12.1-fork.1` aus aktualisieren.
- Web-Oberfläche und E-Mails des Servers verlinken noch auf das Original.
- Anmelden: `http://` funktioniert im LAN. `https://` nur mit öffentlich vertrautem
  Zertifikat, selbst signierte oder private CAs lehnen die Apps ab.
- Neben dem Original: `ssh://`-Links öffnet die zuletzt installierte App, und den
  SSH-Agent (`termoso-ssh-agent`) kann nur eine der beiden gleichzeitig anbieten.
- Eigene Signaturschlüssel (Android, Updater) erzeugt und sichert der Besitzer selbst.
- `deny.toml` nimmt zwei bekannte Meldungen als geprüfte Ausnahmen aus (Freigabe
  26.12.2026): `curve25519-dalek` 4.1.3 (RUSTSEC-2026-0620, nur Nightly-Builds mit
  AVX-512; wir bauen mit Stable) und `chrono` (RUSTSEC-2026-0543, nur nicht mehr
  gepflegt). Beide Einträge entfernen, sobald das Original sie behebt.
