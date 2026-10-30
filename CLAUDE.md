# CLAUDE.md

Richtlijnen voor Claude Code in deze repository.

## Wat dit is

**DisasterRelieveAssistant** ("Rampenhulp") is een Android-app voor gemeenschappen (bijv. een kerkelijke gemeente, buurt of vereniging) om tijdens een ramp, zonder internet,
stroom of server, een gedeeld beeld op te bouwen: huizen en statussen van leden, kaartmarkeringen, foto's, taken met een
coordinator, locaties van hulpverleners en weer. Toestellen synchroniseren peer-to-peer via lokaal wifi, Wi-Fi Aware en
Bluetooth.

De functionele en technische afspraken staan in OpenSpec: `openspec/changes/add-disaster-coordination-app/`
(proposal, specs per capability, design.md met beslissingen D1–D13, tasks.md). Lees die vóór grotere wijzigingen.

## Harde eisen

- **F-Droid-publiceerbaar**: uitsluitend FOSS-afhankelijkheden. Geen Google Play Services, Firebase of andere propriëtaire
  SDK's (`./gradlew checkNoProprietaryDeps` controleert dit). Google Tink en AndroidX zijn wél toegestaan (Apache 2.0).
- Licentie: **GPL-3.0-or-later** (`LICENSE`).
- Geen server/VPS. Internet wordt alleen gebruikt om kaartpakketten (Protomaps + Overpass) en weer (Open-Meteo, MeteoAlarm)
  op te halen, altijd zonder API-key.
- Taal van UI en OpenSpec-artifacts: Nederlands.

## Bouwen

Toolchain op deze machine: JDK 21 in `~/tools/jdk-21.0.12+8`, Android SDK in `~/Android/Sdk` (`local.properties`, niet in git).

```bash
export JAVA_HOME=~/tools/jdk-21.0.12+8
./gradlew test                 # unit-tests (core, sync)
./gradlew :app:assembleDebug   # debug-APK
```

Modules: `core` (pure Kotlin: eventlog, crypto, projecties/domein, PMTiles, zon), `sync` (pure Kotlin: sync-protocol,
peer-selectie, blobs), `transport` (Android: LAN, Bluetooth LE, Wi-Fi Aware), `app` (Compose-UI, opslag, services).

Tests:

```bash
./gradlew test                                  # core + sync (JVM), o.a. simulatie met 30 nodes
./gradlew :app:connectedDebugAndroidTest        # op emulator/toestel: SQLCipher, foto's, adresindex (deïnstalleert de app!)
DRA_NET_TEST=1 ./gradlew :core:test --tests '*ProtomapsLiveTest*'   # echte uitsnede uit de Protomaps-build
```

## Architectuur in het kort

- **Alles is een ondertekend event** (`core/event`): `Event.create(identity, hlc, body)`. De UI leest nooit tabellen maar de
  projectie `Projector.project(events) -> CommunityState`, die volledig opnieuw berekend wordt (deterministisch, volgorde-
  onafhankelijk). Autorisatie (lid, beheerder, ingetrokken) zit in de projector. Nieuwe functionaliteit = nieuw
  `EventBody`-type + afhandeling in `Projector` + test. **Bestaande eventtypes/velden nooit hernoemen**: oudere toestellen en
  logs moeten ze blijven lezen (anders MAJOR-bump).
- **Mensen centraal** (2.0): een `Person` (gemeenschapslid) heeft groep, kwetsbaarheden, optioneel woonadres en vier
  statussen (contact, gezondheid, verblijf, behoeften; behoeften worden taken). Adressen worden niet apart aangemaakt:
  een `Address` bestaat in de projectie zolang een persoon er woont (`AddressRef` reist mee in het persoonsevent; sleutel
  uit `AddressKeys` op genormaliseerd adres). Bewoondheid, aanwezigen en ernst zijn afgeleid; "status opnemen" is een taak
  per adres die zichzelf afrondt. Filters voor scherm Mensen en kaart: `PeopleFilter`. Een hulpverlener (`Member`) kan aan
  een persoon gekoppeld zijn (`member_person_linked`).
- **Taken**: status is afgeleid (verzoek = nog geen prioriteit, open, in uitvoering, afgerond). "Status opnemen" krijgt in
  de projector standaard P2 en 1 hulpverlener, behoeften en gemeenschapstaken beginnen als verzoek. De takenlimiet
  (max. taken tegelijk per hulpverlener) is een gemeenschapsinstelling (`task_limit_set`, `Settings.taskLimit`, default 2).
- **Weer**: Open-Meteo plus de MeteoAlarm-feed van het land dat de coordinator kiest (`community_settings`). Land- en
  regiolijst zitten offline in `assets/weather/regions.json` (`scripts/gen_meteo_regions.py` uit de MeteoAlarm-geocodes);
  `WarningArea` + `WeatherParsers.local` bepalen welke waarschuwingen lokaal zijn (code, EMMA_ID uit de link, naam, of
  polygoon). `DeploymentService.watchWeather` meldt nieuwe/zwaardere lokale waarschuwingen.
- **Locaties** zijn geen events maar `LocationRecord` (laatste waarde per lid, ondertekend).
- **Sync** (`sync`): `SecureChannel` (HMAC op community-sleutel + Ed25519, daarna AES-GCM) → `SyncSession` (uurblok-
  samenvattingen, events, daarna blob-delen in prioriteit; nieuwe events gaan voor). `SyncEngine` kiest peers
  (`PeerSelector`); bij `maxConnections` open verbindingen stopt zoeken/uitgaand verbinden, inkomend wordt altijd
  geaccepteerd.
- **Blobs** (foto's, kaartpakketten) zijn content-addressed in delen van 256 KB (`FileBlobStore`); welke blobs gewenst zijn
  en in welke volgorde bepaalt `WantedBlobs`.
- **Kaart**: `MapPackages` downloadt een Protomaps-uitsnede (`core/pmtiles`, HTTP range requests) in overzicht (z0–12) en
  detail (z13–15) plus een Overpass-adresindex (`AddressIndex`, SQLite FTS4). `activeArchive()` voegt actieve pakketten
  samen; de stijl (`assets/map/style.json`, gegenereerd met `@protomaps/basemaps`) en glyphs/sprites zitten offline in
  de assets.
- **Dienst**: `DeploymentService` (voorgrond, partial wakelock) draait de sync-engine, deelt locatie, haalt weer op zodra
  er internet is en meldt statusverzoeken/toewijzingen en weerswaarschuwingen.
- UI: Compose, simpele back stack in `ui/Nav.kt`; geen ViewModels, schermen lezen `Repository` direct.

## Emulator-tips

- Emulators zitten elk achter een eigen NAT: LAN-sync, Bluetooth en Wi-Fi Aware tussen twee emulators werkt niet; test die
  op echte toestellen.
- Locatie zetten: `adb emu geo fix <lon> <lat>`. Vliegtuigmodus: `adb shell cmd connectivity airplane-mode enable`.
- De release-APK bevat alleen ARM-bibliotheken; de emulator draait hem via ARM-vertaling.

## Versiebeheer (semantic versioning) — bump bij ELKE build

- De versie staat in `app/build.gradle.kts`: `versionName = "MAJOR.MINOR.PATCH"`.
- **Elke keer dat er een APK gebouwd wordt, wordt eerst de versie gebumpt**, naar het type wijziging sinds de vorige
  build: alleen bugfixes → PATCH; nieuwe/gewijzigde functionaliteit (compatibel) → MINOR (patch naar 0); breaking change
  (bijv. sync-protocol of eventformaat niet meer leesbaar voor oudere versies) → MAJOR (minor en patch naar 0).
  Eén bump per build; het zwaarste type wint.
- `versionCode = MAJOR*10000 + MINOR*100 + PATCH`, altijd in lockstep en strikt oplopend (F-Droid-eis).
- Gebruik het script, dat bumpt, bouwt, ondertekent, verifieert en kopieert:

```bash
scripts/release.sh patch   # of minor / major
```

## Ondertekening en APK-naam

- Release-APK's zijn **altijd ondertekend** met `keystore/release.jks`; wachtwoorden en alias staan in
  `keystore.properties`. Beide staan in `.gitignore` en mogen **nooit** gecommit of in chat getoond worden.
  Maak een back-up van de keystore: zonder dezelfde sleutel kunnen leden geen updates over een bestaande installatie
  heen zetten (ook niet bij het doorgeven van de APK tussen telefoons).
- De APK heet **`DisasterRelieveAssistant-v<versionName>.apk`** (bijv. `DisasterRelieveAssistant-v1.0.0.apk`). Gradle
  zet die naam zelf; `scripts/release.sh` kopieert het resultaat naar `dist/` en naar `~/Sync/apps/Apks` (die map synchroniseert naar andere toestellen).
- Debug-builds heten `DisasterRelieveAssistant-v<versionName>-debug.apk` en zijn niet voor distributie.
