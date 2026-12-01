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
  op te halen en (als de gebruiker het aanzet) voor delen via openbare Nostr-relays, altijd zonder API-key.
- Taal van OpenSpec-artifacts en code-commentaar: Nederlands. De UI is Nederlands én Engels (zie "Vertaling").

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
DRA_NET_TEST=1 ./gradlew :sync:test --tests '*RelayLiveTest*'      # ingebouwde Nostr-relays testen en via de beste uitwisselen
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
- **UI-afspraken voor gebruik onder stress** (change `ux-stress-simplification`): na elke actie een melding via
  `LocalFeedback` (`Feedback.pending` = uitgesteld vastleggen met "Ongedaan maken", `Feedback.revertible` = vorige waarde
  terugzetten); hoofdactie in `BottomActionBar`; nodige uitleg als `Notice`, niet als `Hint`; status/prioriteit nooit
  alleen in kleur (`severityIcon`, `PriorityBadge`); hoogstens één blokkerende dialoog (`AppRoot`).
  Uitleg bij het eerste bezoek aan Nu/Taken/Mensen: `ui/Tutorial.kt` (stappen in `Tutorials`, doelen met
  `Modifier.tutorialTarget(id)`, coordinators een eigen uitgebreide set); gezien per telefoon in `Settings.tutorialsSeen`.
- **Taken**: drie prioriteiten (`PRIORITY_HIGH/MEDIUM/LOW` = 1/2/3); status is afgeleid (verzoek = nog geen prioriteit, open, in uitvoering, afgerond). "Status opnemen" krijgt in
  de projector standaard prioriteit hoog en 1 hulpverlener, behoeften en gemeenschapstaken beginnen als verzoek. De takenlimiet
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
- **Delen via internet** (2.26, `sync/relay`, `app/.../sync/InternetSharing.kt`): openbare Nostr-relays als postbus, geen
  eigen server. Batches events (CBOR, deflate, AES-GCM) als NIP-78-event (kind 30078) met een wegwerp-secp256k1-sleutel
  (`Schnorr`, BIP-340) en een tag die per dag wisselt. `RelayMailbox`: eerst ophalen, dan alles versturen wat nog niet
  op een relay gezien is (ook events van anderen: brug tussen groepen). Alleen events; foto's en locaties niet.
  Versleuteld met een aparte **internetsleutel** (los van de gemeenschapssleutel voor Bluetooth/wifi): per lid
  verzegeld met zijn X25519-sleutel (`member_box_key`, `internet_key`); coordinator-telefoons maken automatisch een
  nieuwe bij "toegang afnemen" en delen hem uit aan nieuwe leden (`InternetKeys`). Standaard uit: pas als een coordinator
  het voor de gemeenschap aanzet (`internet_sharing_set`) komen er sleutels en relays; anders is de schakelaar bij
  iedereen grijs. Per telefoon staat het daarna ook nog uit tot de gebruiker het aanzet (`Settings.shareInternet`). Relays: de
  coordinator-telefoon test kandidaten (`RelayChooser`, ingebouwde lijst `BUILTIN`) bij de kaartdownload en wekelijks
  en legt de beste vast (`relays_set`). Bij Bluetooth/wifi weigert de engine peers van wie de toegang is afgenomen
  (`SyncNode.acceptsPeer`).
- **Blobs** (foto's, kaartpakketten) zijn content-addressed in delen van 256 KB (`FileBlobStore`); welke blobs gewenst zijn
  en in welke volgorde bepaalt `WantedBlobs`.
- **Kaart**: `MapPackages` downloadt een Protomaps-uitsnede (`core/pmtiles`, HTTP range requests) in overzicht (z0–12) en
  detail (z13–15) plus een Overpass-adresindex (`AddressIndex`, SQLite FTS4). `activeArchive()` voegt actieve pakketten
  samen; de stijl (`assets/map/style.json`, gegenereerd met `@protomaps/basemaps`) en glyphs/sprites zitten offline in
  de assets.
- **Dienst**: `DeploymentService` (voorgrond, partial wakelock) draait de sync-engine, deelt locatie, haalt weer op zodra
  er internet is en meldt statusverzoeken/toewijzingen en weerswaarschuwingen.
- UI: Compose, simpele back stack in `ui/Nav.kt`; geen ViewModels, schermen lezen `Repository` direct.

## Vertaling

- Elke UI-tekst gaat door `tr("Nederlandse tekst")` (`core/i18n/I18n.kt`); de Nederlandse tekst is de sleutel. Met
  argumenten is hij een opmaakpatroon: `tr("Al %s uur geen nieuws", uren)` (nooit `$naam` in de tekst), meervoud met
  `trn(n, "%d taak", "%d taken")`. Engels staat in `core/i18n/En.kt`; `I18nTest` faalt bij een ontbrekende of
  overbodige vertaling of afwijkende `%`-velden. Een Nederlandse tekst wijzigen = ook de sleutel in `En.kt` aanpassen.
- Taal: Instellingen › Taal (`Settings.language`: zoals telefoon / Nederlands / English). Zoals telefoon = Nederlands als
  de telefoon Nederlands is, anders Engels. De taal wordt bij het starten gekozen (`App`); wisselen herstart de app
  (`util/restartApp`), dus vooraf berekende teksten (projectie, uitleg, `MarkerKinds`) mogen gewoon `tr()` gebruiken.
- De kaartstijl is gegenereerd met Nederlandse labels; `MapPackages.styleJson` wisselt `name:nl` voor `name:en`.
- Teksten die in events terechtkomen (titels, berichten) blijven in de taal van wie ze schreef.

## Woorden in de UI

Eén woord per begrip (goedgekeurde woordenlijst, change `ux-stress-simplification` D12). Eventnamen en enumwaarden
blijven ongewijzigd (bijv. `Role.ADMIN`), alleen de labels volgen deze lijst.

| Niet | Wel |
|---|---|
| community | gemeenschap |
| beheerder | coordinator |
| inzet actief / gestopt, starten / stoppen | delen met anderen aan / uit, aanzetten / uitzetten |
| relay, Nostr, sync via internet | delen via internet (relays alleen op het scherm Gegevens delen) |
| laatste sync, synchroniseert met n | bijgewerkt … geleden, wisselt gegevens uit met n telefoons |
| peers, toestellen | telefoons (technische details alleen op het scherm Gegevens delen) |
| Synchronisatie (menu) | Gegevens delen |
| kaartpakket(ten), adresindex | offline kaart(en), adreslijst |
| verzoek, open, in uitvoering, afgerond | nog beoordelen, wacht op iemand, bezig, klaar |
| aanmelden / afmelden / afronden | Ik doe dit / Gaat me niet lukken / Klaar |
| statusupdate vragen, update plaatsen | vragen hoe het gaat, bericht plaatsen |
| overboekt, takenlimiet | te veel mensen, maximaal n taken tegelijk |
| gemeenschapstaak | taak |
| behoefte, behoefte melden | hulpvraag, hulp vragen (knop: Hulpvraag aanmaken) |
| verblijf | waar is … nu? |
| niet aangetroffen | niet thuis |
| tijdlijn | geschiedenis |
| markering plaatsen | iets op de kaart zetten |
| hulpverlener toelaten, intrekken | iemand toelaten, toegang afnemen |
| ontkoppelen | dit is iemand anders / dit ben ik niet |

Engels volgt dezelfde lijn: community, coordinator, helper, task, help request, "Sharing with others on/off",
"Data sharing", offline map(s), address list, To review / Waiting for someone / In progress / Done,
"I'll do this" / "I can't make it" / "Done", "Check status", "Create help request".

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

## F-Droid

- F-Droid bouwt elke tag `v<versionName>` uit GitHub na en publiceert **onze** ondertekende APK (reproduceerbare build,
  `Binaries` + `AllowedAPKSigningKeys` in fdroiddata `metadata/org.disasterrelieveassistant.yml`). Daarom staan in
  `app/build.gradle.kts` `vcsInfo.include = false` en zijn de ArtProfile-taken uit; niet terugdraaien.
- Store-teksten, icoon en screenshots staan in `fastlane/metadata/android/` (nl-NL en en-US). Per uitgebrachte versie
  een `changelogs/<versionCode>.txt` (max. 500 tekens) in beide talen.
- Uitbrengen: `scripts/release.sh <soort>`, changelogs schrijven, committen, dan `scripts/publish.sh` (tag, push,
  GitHub-release met de APK). `publish.sh` werkt ook `fdroid/org.disasterrelieveassistant.yml` bij (versie en getagde
  commit) en commit dat; die yml niet met de hand bijwerken.
- Screenshots opnieuw maken: emulator (Pixel 7, 1080x2400) met internet starten en `scripts/screenshots.sh` draaien
  (`ScreenshotTest` vult een verzonnen gemeenschap; wist de app-data).

## Ondertekening en APK-naam

- Release-APK's zijn **altijd ondertekend** met `keystore/release.jks`; wachtwoorden en alias staan in
  `keystore.properties`. Beide staan in `.gitignore` en mogen **nooit** gecommit of in chat getoond worden.
  Maak een back-up van de keystore: zonder dezelfde sleutel kunnen leden geen updates over een bestaande installatie
  heen zetten (ook niet bij het doorgeven van de APK tussen telefoons).
- De APK heet **`DisasterRelieveAssistant-v<versionName>.apk`** (bijv. `DisasterRelieveAssistant-v1.0.0.apk`). Gradle
  zet die naam zelf; `scripts/release.sh` kopieert het resultaat naar `dist/` en naar `~/Sync/apps/Apks` (die map synchroniseert naar andere toestellen).
- Debug-builds heten `DisasterRelieveAssistant-v<versionName>-debug.apk` en zijn niet voor distributie.
