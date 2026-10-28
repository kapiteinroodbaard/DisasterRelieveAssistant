# Design

## Context

Greenfield Android-app; zie proposal.md voor de motivatie en de specs voor het gedrag. Randvoorwaarden die de aanpak sturen:

- Geen internet, stroom of telefonie tijdens de ramp; geen eigen server of VPS, ook niet als rendezvous.
- Publicatie op F-Droid: alleen FOSS-afhankelijkheden, geen Google Play Services (dus geen Nearby Connections, Fused Location, Firebase).
- Schaal: ~150 leden en maximaal ~40 hulpverleners met de app per community.
- De gemeenschapslocatie (bv. een kerkgebouw of buurthuis) heeft een wifi-router die mogelijk op een powerbank draait, zonder internet.
- De meeste hulpverleners installeren de app pas tijdens de ramp; minstens één persoon heeft vooraf een kaartpakket gedownload.

## Goals / Non-Goals

**Goals:**
- Eventual consistency tussen alle toestellen zonder centrale autoriteit, met tolerantie voor langdurige netwerkpartities.
- Eén transport-abstractie waarachter LAN, Wi-Fi Aware en Bluetooth uitwisselbaar zijn.
- Zuinig met batterij en bandbreedte: in rust weinig radioverkeer.

**Non-Goals:**
- Synchronisatie via internet (uitgesteld; de abstractie moet een later transport wel toelaten).
- Sleutelrotatie of het uitsluiten van een verloren toestel van het lezen van data; de community is tijdelijk en misbruik wordt onwaarschijnlijk geacht.
- Harde garanties op limieten over partities heen (zie overboeking).
- iOS.

## Decisions

### D1. Ondertekend, append-only eventlog als datamodel
Alle communitydata is een verzameling onveranderlijke events: `{id = hash(inhoud), auteur (publieke sleutel), HLC-tijdstempel, type, payload, handtekening}`. De zichtbare toestand (huizen, taken, ...) is een projectie over het log.
- Merge-regels: statusvelden last-writer-wins op HLC (met auteur-sleutel als tiebreaker); aanmeldingen op taken als verzameling aanmeld/afmeld-events per (taak, lid); updates en markeringen zijn append-only; verwijderen via tombstone-events.
- Geeft gratis een statusgeschiedenis (spec households) en maakt doorgeven door derden veilig: de handtekening bewijst de auteur.
- Alternatief: een CRDT-bibliotheek (Automerge/Yjs). Afgewezen: extra afhankelijkheid en minder zicht op autorisatie per event; ons domein heeft eenvoudige merge-semantiek.
- Alternatief: gedeelde SQLite-database met rij-sync. Afgewezen: conflictafhandeling en autorisatie zijn lastiger.

### D2. Autorisatie als projectie over het log
Lidmaatschap en rollen zijn events: `community_aangemaakt` (oprichter = beheerder), `lid_toegevoegd` (ondertekend door de uitnodiger), `rol_gewijzigd` en `lid_ingetrokken` (alleen door een beheerder). Een event is geldig als de auteur op het moment van het event (causaal, via HLC) geldig lid was met de vereiste rol. Bij synchronisatie worden lidmaatschapsevents altijd vóór andere events overgedragen, zodat een ontvanger de keten kan controleren.
- Intrekken treft alleen de ingetrokken sleutel; events van die sleutel met een tijdstempel na intrekking worden genegeerd, eerdere blijven gemarkeerd zichtbaar.
- Conflict "twee beheerders degraderen elkaar offline": deterministisch oplossen op HLC-volgorde; acceptabel gegeven de context.

### D3. Versleuteling
- Bij toetreden geeft de uitnodiger via de lokale verbinding (na QR-scan) de community-sleutel door; synchronisatie gebeurt alleen tussen toestellen die elkaars lidmaatschap kunnen verifiëren (wederzijdse handshake met de identiteitssleutels).
- Opslag op het toestel versleuteld (SQLCipher, sleutel in Android Keystore). Geen aparte app-vergrendeling: de schermvergrendeling van het toestel volstaat (de app-vergrendeling is in 1.6.0 verwijderd).
- Crypto: Ed25519 voor handtekeningen, X25519/AES-GCM voor de sessies, via Google Tink (Apache 2.0, pure Java, geen Play Services nodig).
- Alternatief: libsodium via een JNI-binding. Afgewezen: native code maakt de reproduceerbare F-Droid-build complexer, zonder functioneel voordeel.

### D4. Transport-abstractie met drie implementaties
Eén interface "verbind met peer, verplaats frames en blobs". Implementaties in volgorde van voorkeur:
1. **LAN**: ontdekken via NSD/mDNS, data via TCP. Uitwijkpad bij client-isolatie of geblokkeerde multicast: QR-code met IP:poort.
2. **Wi-Fi Aware (NAN)**: ontdekken en een directe datalink zonder router; TCP over de link-local IPv6-verbinding. Alleen op toestellen met `FEATURE_WIFI_AWARE`.
3. **Bluetooth**: BLE voor ontdekken (advertentie bevat community-tag, node-tag, digest van het eigen log en de L2CAP-PSM), L2CAP-CoC voor data.
   - Geen RFCOMM-terugval: L2CAP-CoC is beschikbaar op elk ondersteund toestel (Android 10+), en RFCOMM zou het vaste Bluetooth-adres van de peer vereisen terwijl BLE alleen een tijdelijk adres geeft. Werkt Bluetooth op een toestel slecht, dan lopen gegevens via LAN, Wi-Fi Aware of andere peers. Herzien als de toestelverificatie (taak 17.5) problemen op specifieke toestellen laat zien.
- Knit (F-Droid) gebruikt dezelfde combinatie Wi-Fi Aware + BLE achter één transportseam en dient alleen als inspiratie; alle code wordt zelf geschreven.
- Wi-Fi Direct en LocalOnlyHotspot alleen voor app-distributie (spec app-distribution), niet voor sync, vanwege wisselend gedrag per fabrikant.

### D5. Sync-protocol: digest-gebaseerde anti-entropy met roterende peers
- Elk toestel adverteert een korte digest van zijn log. Gelijke digest = niets te doen; geen verbinding nodig.
- Bij verschil: uitwisseling van samenvattingen (bijv. per tijdsblok een hash, recursief verfijnen) om ontbrekende event-id's te vinden, daarna overdracht.
- Maximum K open verbindingen (start K = 4, instelbaar) begrenst alleen het eigen gedrag: bij K of meer open verbindingen stopt het toestel met scannen/zoeken en zet het geen uitgaande verbindingen op. Inkomende verbindingen worden altijd geaccepteerd, ook boven K; het totaal kan dan tijdelijk boven K uitkomen. Fysieke grenzen van een transport (bv. het aantal gelijktijdige Bluetooth-verbindingen dat de radio aankan) blijven gelden.
- Na een sync-ronde wordt een verbinding gesloten (zowel uitgaand als inkomend), zodat inkomende verbindingen kortlevend zijn; daarna kiest het toestel een peer die het langst niet gesproken is of een afwijkende digest heeft.
- Prioriteitswachtrij per verbinding: lidmaatschapsevents → overige events → foto's → kaartpakketten. Events worden tussen blob-delen door verstuurd.

### D6. Blobs content-addressed en in delen
Foto's en kaartpakketten zijn blobs, geïdentificeerd door hun hash, opgedeeld in delen van ~256 KB met eigen hash. Ontvanger houdt bij welke delen hij heeft, vraagt ontbrekende delen op bij elke peer die ze heeft en hervat na onderbreking. Events verwijzen naar blobs via hun hash.

### D7. Locaties buiten het permanente log
Bij 40 hulpverleners en een interval van 1 minuut ontstaan ~57.000 locatie-events per dag. Locaties worden daarom als vervangbaar "laatste-waarde"-record per lid gesynchroniseerd (alleen de nieuwste per lid wordt bewaard en doorgegeven), niet als permanent event. Grijs tonen na 5 minuten zonder nieuwere locatie (instelbaar). Locatie via Android `LocationManager` (GPS + netwerk) in een foreground service.

### D8. Foto's
Langste zijde maximaal 1600 px, JPEG-kwaliteit ~75 (doel 200-500 KB per foto), EXIF-metadata verwijderd behalve opnametijd. Daarnaast een kleine voorvertoning (~256 px) die meegaat als eerste deel van de blob en dient als kaarticoon. Bij ~40 hulpverleners en enkele honderden foto's blijft dit ruim binnen de opslag van een telefoon.

### D9. Kaartpakket: Protomaps PMTiles + Overpass-adresindex
- Tegels: uitsnede uit de publieke Protomaps-build (OSM-data, vectortegels, ODbL) via `pmtiles extract` op een HTTP-bron met range requests; tot zoom 15. Een stad is naar verwachting 10-50 MB. Weergave met MapLibre Native.
- Overzicht eerst: het pakket wordt opgesplitst in een overzichtsdeel (zoom 0-12) en een detaildeel (zoom 13-15); het overzichtsdeel heeft hogere synchronisatieprioriteit.
- Adressen: één Overpass-query naar alle objecten met `addr:*` binnen het kader, omgezet naar een SQLite-bestand met FTS-zoekindex en coördinaten (ook voor "dichtstbijzijnde adres").
- Pakketmetadata als event: gebied (bbox), downloaddatum, hashes van de delen. Nieuwste per overlappend gebied wint.
- De bron-URL's zijn instelbaar zodat een gewijzigde Protomaps-URL geen nieuwe release vereist.
- Alternatief: tegels van tile.openstreetmap.org. Afgewezen: bulk-download is in strijd met de OSM-gebruiksvoorwaarden. Alternatief: eigen tegels bouwen met Planetiler. Uitgesteld; alleen nodig voor extra OSM-kenmerken (bijv. AED's).

### D10. Weer
- Verwachting: Open-Meteo (KNMI HARMONIE-modellen voor NL, "seamless" daarbuiten), zonder key.
- Waarschuwingen: MeteoAlarm Atom/CAP-feed per land, zonder key. Toewijzing aan de community via de regiocode (EMMA_ID) die een beheerder eenmalig kiest bij het aanmaken van de community, of later bij de weerinstellingen.
- Zonsopgang/-ondergang: lokaal astronomisch berekend.
- Plek: de locatie van de gemeenschap (`community_location_set`-event, alleen beheerders), gekozen bij het aanmaken via Nominatim (OpenStreetMap, alleen op verzoek van de gebruiker), de huidige locatie of coördinaten. Dezelfde locatie en straal bepalen het eerste kaartpakket, dat direct na het aanmaken wordt gedownload.
- Resultaat wordt een `weer_opgehaald`-event (ophaaltijd, geldigheid, payload) dat via sync verspreidt.

### D11. App-distributie
De app deelt zijn eigen geïnstalleerde APK (F-Droid levert een universele APK). Via wifi: embedded HTTP-server op het bestaande netwerk of op een LocalOnlyHotspot, met QR-codes voor netwerk en URL. Niet via Bluetooth: Android bepaalt bij ontvangst via OBEX het type uit de bestandsextensie en weigert `.apk` ("mimeType is null or in unacceptable list"), ongeacht het meegestuurde type; ook F-Droid loopt hier tegenaan. Hernoemen (bijv. `.zip`) zou werken maar vraagt de ontvanger om het bestand terug te hernoemen; het eigen wifi-netwerk is eenvoudiger en sneller. Delen via Bluetooth is daarom in 1.7.0 verwijderd. Praktijk (Pixel 9 Pro XL → Pixel Tablet): browsers met "alleen HTTPS" (IronFox/Firefox) proberen eerst TLS op de poort; de server sluit zo'n verbinding direct (eerste byte 0x16), zodat de browser meteen "Doorgaan naar HTTP-website" aanbiedt in plaats van te blijven laden. Een LocalOnlyHotspot start niet terwijl het toestel op een DFS-kanaal (bijv. 5260 MHz) met wifi verbonden is; de app legt dat uit. De hotspot-interface heet per toestel anders (wlan2 op een Pixel 9) en wordt herkend als de interface die er vóór het starten nog niet was.

### D12. Takenmodel als projectie
Taakstatus wordt afgeleid: nieuw (geen prioriteit), open (prioriteit, geen aanmeldingen), in uitvoering (≥ 1 aanmelding), afgerond (afrond-event). Overboeking = aantal aanmeldingen > maximum; uitsluitend weergave, geen automatische correctie. WIP-limiet wordt lokaal afgedwongen bij eigen aanmeldingen; toewijzing door een beheerder is een apart event dat de limiet mag overschrijden. Statusupdate-verzoeken krijgen per ontvanger een `ontvangen`-event bij synchronisatie, zodat de coordinator de afleverstatus ziet. Het logboek van de coordinator is eveneens een projectie: de projector schrijft een regel bij elk event dat hij doorvoert, zodat er geen nieuw eventtype nodig is, geweigerde wijzigingen er niet in komen en elk toestel hetzelfde logboek heeft.

### D13. Kaartmarkeringen en vrije tekst (voorstel, ter review vóór de bouw)
De markeringstypen zijn data in de app (enum + icoon + label), niet hard in de UI, zodat aanvullen geen specwijziging vraagt. Elke markering heeft een vrij tekstveld voor toelichting; "Anders" voor wat er niet tussen staat.

**Kaartmarkeringen** (icoon + naam onder het icoon):

| Categorie | Typen |
|---|---|
| Gevaar | Brand, Gaslek / gaslucht, Instortingsgevaar, Hoogspanning / losse kabels, Chemisch gevaar, Overstroming / staat onder water |
| Bereikbaarheid | Weg afgesloten, Weg begaanbaar met moeite, Brug ingestort, Brug begaanbaar, Omgevallen boom, Puin op de weg |
| Voorzieningen | Oplaadplek telefoon, Drinkwater, Voedseldistributie, Onderdak / opvang, EHBO-post, Toilet, Wifi-punt (sync) |
| Organisatie | Coordinatiecentrum, Checkpoint, Verzamelpunt, Hulpdiensten aanwezig |
| Overig | Foto (automatisch bij fotomarkering), Anders |

**Hulpvragen en hulpaanbod** zijn geen lijst maar vrije tekstvelden per item (spec households), zodat het veld alles dekt wat een lijst zou missen. Elke hulpvraag wordt een eigen taak; de tekst van de hulpvraag is de taaktitel.

## Risks / Trade-offs

- [Wi-Fi Aware wordt niet door alle toestellen ondersteund en gedraagt zich per fabrikant anders] → Bluetooth is altijd beschikbaar als terugvaloptie; testen op een set toestellen van de leden.
- [Router van de gemeenschapslocatie heeft client-isolatie of blokkeert multicast] → QR-uitwijkpad met IP:poort; een voorbereidingschecklist en een "test verbinding"-functie.
- [Android beperkt achtergrondwerk (Doze, fabrikant-specifieke batterijbesparing)] → foreground service met permanente notificatie tijdens actieve inzet; instructie om batterij-optimalisatie uit te zetten.
- [Batterijverbruik door locatie en radio's terwijl stroom schaars is] → digest-advertenties voorkomen onnodige verbindingen; locatie-interval instelbaar.
- [Kaartpakket over BLE op oude toestellen kan 15+ minuten duren] → overzicht-eerst, hervatbare delen, meerdere bronnen tegelijk.
- [Protomaps-URL's kunnen veranderen; hotlinken wordt afgeraden] → eenmalige uitsnede per gebied en instelbare bron-URL.
- [Verloren toestel kan nieuwe leden toelaten en data lezen] → geaccepteerd; beheerder ziet de uitnodigingsketen en kan intrekken.
- [Overboeking en dubbele huizen ontstaan onvermijdelijk bij partities] → zichtbaar maken en de coordinator laten beslissen.
- [Klokken van toestellen lopen uiteen] → HLC voor ordening; tijden in de UI tonen als relatieve ouderdom met de klok van de ontvanger als referentie.
- [Één beheerder raakt toestel kwijt] → app adviseert meerdere beheerders.
- [Een toestel waar veel peers tegelijk op inloggen (bv. van de coordinator in het centrum) raakt overbelast doordat inkomende verbindingen niet begrensd worden] → verbindingen sluiten na elke sync-ronde, en toestellen met gelijke digest verbinden niet; zo blijven gelijktijdige inkomende verbindingen in de praktijk beperkt.

## Open Questions

- Review van de lijst met kaartmarkeringen in D13 door de gebruiker vóór de bouw; aanpassingen veranderen alleen data, niet de specs.
