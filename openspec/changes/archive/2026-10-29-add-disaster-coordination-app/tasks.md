# Tasks

## 1. Projectopzet

- [x] 1.1 Maak een Android-project (Kotlin, Jetpack Compose, minSdk 29) met modules `app`, `core` (eventlog/domein, pure Kotlin), `sync` en `transport`; verifieer met `./gradlew assembleDebug` dat de app op een toestel start
- [x] 1.2 Voeg alleen FOSS-afhankelijkheden toe (Tink, SQLCipher, Room, MapLibre Native) en verifieer met `./gradlew dependencies` dat er geen `com.google.android.gms`- of Firebase-artefacten in de dependency tree zitten
- [x] 1.3 ~~Voeg LICENSE (GPL-3.0-or-later) toe en richt CI in die build, unit-tests en de GMS-check uit 1.2 draait; verifieer dat CI groen is~~ — herbeoordeeld en verplaatst naar `people-centric-community` taak 9.1

## 2. Eventlog-kern (D1)

- [x] 2.1 Implementeer het eventformaat (id = hash, auteur, HLC, type, payload, handtekening) met canonieke serialisatie; verifieer met unit-tests dat hetzelfde event op twee toestellen dezelfde id oplevert
- [x] 2.2 Implementeer de hybrid logical clock; verifieer met tests voor klokverschil tussen toestellen en monotone opvolging
- [x] 2.3 Implementeer ondertekenen en verifiëren met Ed25519 via Tink; verifieer met tests dat een gewijzigde payload of verkeerde auteur wordt verworpen
- [x] 2.4 Implementeer de versleutelde eventstore (SQLCipher, sleutel in Android Keystore) met idempotent toevoegen; verifieer met een instrumentatietest dat dubbel ontvangen events één keer worden opgeslagen en de database zonder sleutel onleesbaar is
- [x] 2.5 Implementeer het projectieraamwerk met last-writer-wins, set-semantiek en tombstones; verifieer met property-tests dat dezelfde events in willekeurige volgorde dezelfde toestand opleveren

## 3. Identiteit en community (spec community-identity, D2, D3)

- [x] 3.1 Bouw de eerste-start-flow: sleutelpaar aanmaken, naam invoeren, eigen identiteits-QR tonen; verifieer met een UI-test
- [x] 3.2 Implementeer `community_aangemaakt` en de beheerdersrol van de oprichter; verifieer met unit-tests van de lidmaatschapsprojectie
- [x] 3.3 Implementeer toetreden: QR van de nieuwe gebruiker scannen, bevestigen, `lid_toegevoegd` met uitnodiger, en overdracht van de community-sleutel via de uitnodigings-QR; verificatie op echte toestellen: zie 17.1
- [x] 3.4 Implementeer de geldigheidscontrole van de uitnodigingsketen op causaal tijdstip; verifieer met tests voor geldige ketens, ingetrokken uitnodigers en vervalste toelatingen
- [x] 3.5 Implementeer rollen wijzigen (alleen beheerder) en het advies bij één beheerder; verifieer met tests dat een rolwijziging door een hulpverlener genegeerd wordt
- [x] 3.6 Implementeer intrekken (alleen de persoon zelf, eerdere events gemarkeerd) en het beheerdersoverzicht van nieuwe leden met uitnodigingstak; verifieer met tests en een UI-test
- [x] 3.7 ~~App-vergrendeling via de schermvergrendeling van het toestel~~ — vervallen in 1.6.0: niet nodig, verwijderd

## 4. Sync-engine (spec peer-sync, D5)

- [x] 4.1 Definieer de transport-interface (verbinden, frames, blobs) en een in-memory transport voor tests; verifieer met een unit-test die twee nodes laat verbinden
- [x] 4.2 Implementeer de wederzijdse handshake die lidmaatschap verifieert vóór data-uitwisseling; verifieer dat een niet-lid geen communitydata ontvangt
- [x] 4.3 Implementeer de logdigest en het vinden van ontbrekende events via samenvattingen per tijdsblok; verifieer met tests dat twee logs met elk unieke events na één ronde gelijk zijn
- [x] 4.4 Implementeer de prioriteitswachtrij (lidmaatschap → events → foto's → kaart) met voorrang voor nieuwe events; verifieer met een test dat een nieuw event een lopende blob-overdracht inhaalt
- [x] 4.5 Implementeer peer-selectie met rotatie, waarbij maximum K open verbindingen alleen zoeken en uitgaande verbindingen stopt en inkomende verbindingen altijd geaccepteerd worden; verifieer met een simulatie van 30 in-memory nodes dat geen node boven K uitgaande verbindingen opzet, dat een node op K een inkomende verbinding accepteert en dat alle nodes convergeren
- [x] 4.6 Implementeer store-and-forward van andermans events; verifieer met een simulatie A ↔ fietser ↔ B zonder directe verbinding A-B
- [x] 4.7 Draai sync in een foreground service met notificatie en bouw het scherm met synchronisatiestatus (laatste sync, peers, voortgang); verifieer handmatig met de app op de achtergrond (geverifieerd op de emulator)

## 5. Blob-overdracht (D6)

- [x] 5.1 Implementeer content-addressed blobs in delen van ~256 KB met hash per deel; verifieer met tests op corrupte delen
- [x] 5.2 Implementeer hervatten en delen ophalen bij meerdere peers; verifieer met een in-memory test die de verbinding halverwege verbreekt en via een andere peer afmaakt

## 6. LAN-transport (D4)

- [x] 6.1 Implementeer ontdekken via NSD/mDNS en een UDP-baken, en data via TCP; verificatie op echte toestellen: zie 17.2
- [x] 6.2 Implementeer het uitwijkpad met netwerk-QR (IP:poort) en een "test verbinding"-functie; verificatie op echte toestellen: zie 17.3
- [x] 6.3 Schrijf een voorbereidingschecklist voor de router (isolatie uit, powerbank) in de app-help; verifieer dat die vanuit de instellingen te openen is

## 7. Bluetooth-transport (D4)

- [x] 7.1 Implementeer BLE-advertentie met community-tag, node-tag en logdigest, en scannen; verificatie op echte toestellen: zie 17.4
- [x] 7.2 Implementeer de datalink via L2CAP-CoC; verificatie op echte toestellen: zie 17.5

## 8. Wi-Fi Aware-transport (D4)

- [x] 8.1 Implementeer publish/subscribe en een datapad met TCP over de link-local IPv6-verbinding, alleen bij `FEATURE_WIFI_AWARE`; verificatie op echte toestellen: zie 17.6
- [x] 8.2 Implementeer transportkeuze per peer (LAN → Wi-Fi Aware → Bluetooth); verifieer met een test dat een peer die op meerdere manieren bereikbaar is via de snelste wordt gesynchroniseerd en dat een toestel zonder Wi-Fi Aware via Bluetooth synct

## 9. Offline kaart (spec offline-map, D9)

- [x] 9.1 Integreer MapLibre Native met een lokale PMTiles-bron, OSM-bronvermelding en eigen locatie; verifieer dat de kaart in vliegtuigmodus werkt
- [x] 9.2 Bouw "gebied downloaden": kader tekenen, PMTiles-uitsnede via HTTP range requests in een overzichtsdeel (z0-12) en detaildeel (z13-15), met voortgang; verifieer met een download van een kleine stad
- [x] 9.3 Bouw de adresindex: Overpass-query voor `addr:*` binnen het kader → SQLite met FTS; verifieer dat een bekende straat en huisnummer gevonden worden
- [x] 9.4 Publiceer kaartpakketten als event plus blobs met de "nieuwste wint"-regel per gebied en instelbare bron-URL's; verifieer met een test met twee pakketten van hetzelfde gebied
- [x] 9.5 Bouw adres zoeken en "dichtstbijzijnde adres bij tik"; verifieer met UI-tests in vliegtuigmodus

## 10. Huizen en personen (spec households)

- [x] 10.1 Implementeer events en projectie voor huis (locatie, adres, groep, veiligheid, laatste contact) en persoon (gezondheid, bijzonderheden); verifieer met unit-tests inclusief statusgeschiedenis
- [x] 10.2 Bouw snel invoeren: tik op de kaart, groepknoppen met laatst gekozen groep als standaard, namenveld "Achternaam: voornaam, ..."; verifieer met een UI-test
- [x] 10.3 Bouw hulpvragen en hulpaanbod als vrije tekstvelden per huis; verifieer dat elke hulpvraag een eigen taak oplevert en hulpaanbod geen taak
- [x] 10.4 Toon huizen op de kaart met de meest ernstige status als icoon, plus een huisdetailscherm met tijdlijn; verifieer met een UI-test
- [x] 10.5 Bouw de coordinatorfilters (groep, veiligheid, gezondheid, open hulpvraag) voor kaart en lijst; verifieer met UI-tests (geverifieerd op de emulator)
- [x] 10.6 Implementeer detectie van mogelijk dubbele huizen (zelfde groep, binnen enkele meters) en samenvoegen met behoud van alle data; verifieer met unit-tests

## 11. Kaartmarkeringen en foto's (spec map-markers, D8)

- [x] 11.1 Implementeer de fotoverwerking (max 1600 px, JPEG ~75, EXIF strippen, voorvertoning ~256 px) als blob; verifieer met een test dat een foto van 10 MB onder 500 KB uitkomt
- [x] 11.2 Implementeer markeringen (typen uit D13, naam, vrije tekst, bijwerken, verwijderen door auteur of beheerder); verifieer met unit-tests van de projectie
- [x] 11.3 Toon markeringen als icoon of fotominiatuur met naam eronder, met een detailscherm en een fotoviewer met zoom op volledig scherm; verifieer met een UI-test (geverifieerd op de emulator)
- [x] 11.4 Voeg foto's bij huizen toe met dezelfde viewer; verifieer met een UI-test (geverifieerd op de emulator)

## 12. Takencoördinatie (spec task-coordination, D12)

- [x] 12.1 Implementeer de takenprojectie: bronnen (status opnemen, hulpvraag, communitytaak), afgeleide status, prioriteit en maximum; verifieer met unit-tests van de levenscyclus
- [x] 12.2 Implementeer aanmelden, afmelden en overboeking; verifieer met een test waarbij twee partities samen 4/3 aanmelden en alle aanmeldingen blijven staan
- [x] 12.3 Implementeer de WIP-limiet (2, lokaal afgedwongen, andere taken verborgen) en toewijzing door de coordinator boven de limiet met de keuze teruggeven of accepteren; verifieer met unit- en UI-tests
- [x] 12.4 Bouw het coordinatorscherm "nieuw" (taken zonder prioriteit) en het formulier voor communitytaken; verifieer met een UI-test
- [x] 12.5 Implementeer taakupdates (tekst en optioneel foto) en afronden; verifieer met een UI-test
- [x] 12.6 Implementeer statusupdate-verzoeken met een lokale notificatie bij ontvangst en een afleverstatus (niet ontvangen/ontvangen/beantwoord) per hulpverlener; afleverstatus geverifieerd met unit-tests; verificatie op echte toestellen: zie 17.8
- [x] 12.7 Logboek voor de coordinator: afgeleid in de projectie (`CommunityState.activity`), tabblad "Logboek" bij taken met filter per categorie, nieuw-markering en doorklikken; verifieer met unit-tests (volgorde-onafhankelijk, geweigerde wijzigingen niet gelogd)

## 13. Locatie delen (spec location-sharing, D7)

- [x] 13.1 Implementeer locatie vastleggen via `LocationManager` in de foreground service (standaard 1 min, instelbaar, pauzeerbaar); verifieer handmatig op een toestel met de app op de achtergrond (geverifieerd op de emulator)
- [x] 13.2 Synchroniseer locaties als laatste-waarde-record per lid buiten het permanente log; verifieer met een test dat na 100 updates alleen de nieuwste wordt bewaard en doorgegeven
- [x] 13.3 Toon locaties op de kaart met naam en ouderdom, grijs na 5 minuten (instelbaar); verifieer met een UI-test met een gemanipuleerde klok (geverifieerd op de emulator)

## 14. Weer (spec weather-info, D10)

- [x] 14.1 Haal de verwachting op bij Open-Meteo zonder key wanneer er internet is en publiceer een `weer_opgehaald`-event; verifieer met een test tegen een opgenomen response
- [x] 14.2 Haal de MeteoAlarm-feed op en filter op de door de beheerder gekozen regio (EMMA_ID); verifieer met een test tegen een opgenomen Atom-feed
- [x] 14.3 Bereken zonsopgang en -ondergang lokaal; verifieer met tests tegen bekende waarden voor een Nederlandse plaats
- [x] 14.4 Bouw het weerscherm met ophaaltijd, ophaler, verouderingsmarkering, waarschuwingen en bronvermelding; verifieer met een UI-test

## 15. App-distributie (spec app-distribution, D11)

- [x] 15.1 Implementeer de HTTP-server die de eigen APK serveert op het huidige wifi-netwerk, met QR-code van de URL; verifieer door de APK op een tweede toestel via de browser te installeren
- [x] 15.2 Implementeer LocalOnlyHotspot met QR-codes voor netwerk en URL; hotspot-start geverifieerd op de emulator; verificatie op echte toestellen: zie 17.9
- [x] 15.3 ~~Delen via Bluetooth met de Android-deelfunctie~~ — vervallen in 1.7.0: Android weigert `.apk` bij ontvangst via Bluetooth (zie D11); het scherm met installatie-instructie blijft

## 16. Integratie

- [x] 16.4 Terminologie algemeen maken: "router" i.p.v. "kerkrouter", "gemeenschap" i.p.v. "gemeente"; prioriteiten P1–P5 met P3 "Gemiddeld"
- [x] 16.5 Melding bij openen als Bluetooth of wifi uitstaat, of als het toestel ze automatisch uitzet (GrapheneOS-sleutels `bluetooth_off_timeout`/`wifi_off_timeout`)
- [x] 16.6 Knop "Aanmelden" uitgeschakeld met uitleg bij volle WIP of volle taak, in plaats van verborgen
- [x] 16.7 Locatie van de gemeenschap bij het aanmaken (Nominatim, huidige locatie of coördinaten); start meteen kaartdownload en weer; beheerder kan wijzigen onder Kaartpakketten
- [x] 16.9 Navigatie: tabblad, kaartpositie en scrollposities blijven bewaard bij detailschermen; terug na "toon op kaart" keert terug naar het vorige scherm; terug op een ander tabblad gaat eerst naar de kaart; navigatie overleeft een herstart van de activity
- [x] 16.10 ~~Instelling en knop om synchronisatie te pauzeren en te hervatten~~ — vervallen in 1.9.0: in de praktijk gelijk aan de inzet stoppen
- [x] 16.11 Foto's: cameratoestemming vragen vóór de camera (crash), verwerking buiten de schermlevenscyclus ("coroutine scope left the composition"), gekozen foto overleeft een herstart van de activity
- [x] 16.12 Opstartcontrole uitgebreid met batterijoptimalisatie en achtergrondbeperking, met per probleem een knop
- [x] 16.13 App delen getest Pixel 9 Pro XL → Pixel Tablet via bestaand wifi en eigen wifi-netwerk (download + SHA-256 gelijk): hotspot-adres op wlan2 gevonden, HTTPS-poging van de browser direct afgewezen, duidelijke melding bij DFS-kanaal, HEAD zonder body, adres live bijgewerkt
- [x] 16.14 Sync-engine start transports die pas na de start beschikbaar komen (Bluetooth/wifi later aangezet) en herstart uitgevallen transports (Bluetooth uit/aan); advertentie/zoeken alleen naar gestarte transports; melding "Controleer je telefoon" werkt zichzelf bij. Getest Pixel Tablet ↔ Pixel 9 Pro XL via Bluetooth: 63 events en bestandsdelen ontvangen (±30 KB/s)
- [x] 16.8 Weertabellen met kolomkoppen en eenheden; huizen als huisicoon in ernstkleur op de kaart
- [x] 16.15 Kaart opent op de eigen (laatst bekende) positie op zoom 15; scherm "Over Rampenhulp" met versie
- [x] 16.16 Termen: "hulpverlener" i.p.v. "reddingswerker", "groep" i.p.v. "velddienstgroep"; takenlijst toont "Anderen zijn bezig"; opstartcontrole op locatie en locatietoestemming; bewoners met aparte velden voor familienaam en voornamen
- [x] 16.17 Huisscherm herontworpen (kop met ernstkleur, genummerde stappen, grote keuzeknoppen, bijzaken ingeklapt); scherm "Leden" heet "Hulpverleners"

- [x] 16.3 ~~Bereid de F-Droid-metadata voor en verifieer een reproduceerbare build met `fdroid build` lokaal~~ — herbeoordeeld en verplaatst naar `people-centric-community` taak 9.2

## 17. Verificatie op echte toestellen (uitgesteld)

Deze controles vragen twee of meer echte telefoons en zijn bewust uitgesteld; de functionaliteit is gebouwd maar hierop nog niet geverifieerd.

- [x] 17.1 ~~Toetreden: nieuw toestel scant de uitnodiging en ontvangt daarna via synchronisatie alle communitydata~~ — herbeoordeeld en verplaatst naar `people-centric-community` taak 9.4
- [x] 17.2 ~~LAN: twee toestellen op een wifi-router zonder internet vinden elkaar automatisch en synchroniseren~~ — herbeoordeeld en verplaatst naar `people-centric-community` taak 9.5
- [x] 17.3 ~~LAN-uitwijkpad: op een router met client-isolatie of zonder multicast werkt verbinden via netwerk-QR en "test verbinding"~~ — herbeoordeeld en verplaatst naar `people-centric-community` taak 9.5
- [x] 17.4 ~~Bluetooth LE: toestellen met gelijke digest zetten geen verbinding op; met verschillende digest wel~~ — herbeoordeeld en verplaatst naar `people-centric-community` taak 9.6
- [x] 17.5 ~~Bluetooth L2CAP: overdracht van events en een blob van 5 MB tussen twee toestellen; doorvoer vastgelegd~~ — herbeoordeeld en verplaatst naar `people-centric-community` taak 9.6
- [x] 17.6 ~~Wi-Fi Aware: twee ondersteunde toestellen synchroniseren zonder router~~ — herbeoordeeld en verplaatst naar `people-centric-community` taak 9.7
- [x] 17.7 ~~Een nieuw toestel ontvangt het kaartpakket via Bluetooth en toont het overzicht voordat het detail binnen is~~ — herbeoordeeld en verplaatst naar `people-centric-community` taak 9.8
- [x] 17.8 ~~Statusupdate-verzoek: de hulpverlener krijgt bij ontvangst een notificatie; de coordinator ziet ontvangen/beantwoord~~ — herbeoordeeld en verplaatst naar `people-centric-community` taak 9.9
- [x] 17.9 ~~Eigen wifi-netwerk: een tweede toestel verbindt via de QR, opent de link en installeert de APK~~ — herbeoordeeld en verplaatst naar `people-centric-community` taak 9.10
- [x] 17.10 ~~Bluetooth: de APK wordt via de deelfunctie naar een tweede toestel verstuurd en geïnstalleerd~~ — getest Pixel 9 Pro XL → Pixel Tablet (Android 17): ontvanger weigert `.apk`; functie vervallen
- [x] 17.11 ~~Speel het aardbevingsscenario uit de proposal na met minstens 4 toestellen (centrum op router, fietser, graafploeg zonder router, nieuw toestel dat de app en de kaart ontvangt) en verifieer dat alle data convergeert~~ — herbeoordeeld en verplaatst naar `people-centric-community` taak 9.12
- [x] 17.12 ~~Meet het batterijverbruik over 2 uur actieve inzet (locatie 1 min, sync aan) en leg het resultaat vast~~ — herbeoordeeld en verplaatst naar `people-centric-community` taak 9.13
