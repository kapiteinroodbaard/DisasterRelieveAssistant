# Tasks

## 1. Voorbereiding

- [x] 1.1 Archiveer of sync `add-disaster-coordination-app` zodat `openspec/specs/` de capabilities households, task-coordination, community-identity en map-markers bevat; verifieer met `openspec list --specs` en `openspec validate people-centric-community`

## 2. Datamodel en events (core)

- [x] 2.1 Voeg de nieuwe events uit design D3 toe aan `EventBody` en verwijder de huisgerichte events; verifieer met een round-trip-test (encode/decode) per nieuw event en dat een log met een oud `house_created` zonder fout geprojecteerd wordt
- [x] 2.2 Implementeer de adressleutel (D1) met normalisatie op postcode+huisnummer of straat+huisnummer+plaats; verifieer met unit-tests voor gelijke sleutels bij verschillende schrijfwijzen ("Kerkstr. 4" niet gelijk, "kerkstraat  4" wel) en verschillende sleutels voor verschillende huisnummers
- [x] 2.3 Vervang `House`/`Person` in `CommunityState` door `Person` (met contact, gezondheid, verblijf, behoeften, aanbod, kwetsbaarheden, groep, adres) en een afgeleide `Address`; projecteer persoonsevents in `Projector`; verifieer met tests voor invoeren, wijzigen, verwijderen (alleen beheerder) en persoon zonder adres
- [x] 2.4 Leid adressen af uit woonadressen (D2): ontstaan, verdwijnen, positiecorrectie voor alle bewoners, pandveiligheid en foto's op de sleutel; verifieer met tests "twee toestellen, hetzelfde adres", "laatste bewoner verhuist" en "correctie wint"
- [x] 2.5 Implementeer contactregels (D4) en geschiedenis per persoon en per adres; verifieer met tests dat gezondheid/verblijf contact geven, "via een ander" niet als gezien telt, en dat de tijdlijn auteur en tijdstip toont
- [x] 2.6 Bereken bewoondheid, aanwezigen en ernst per adres en tellingen per opvangpin (D5); verifieer met de spec-scenario's "Verlaten woning", "Logeerders", "Sporthal vult zich" en "Opvang opgeheven"

## 3. Taken (core)

- [x] 3.1 Maak "status opnemen" per adres met automatisch afronden en heropenen (D6) en de nieuwe standaardomschrijving; verifieer met tests "Nieuw adres zonder contact", "Laatste bewoner gesproken" en "Nieuwe bewoner erbij"
- [x] 3.2 Maak behoeften tot taken (`NEED`, D7) met locatie uit verblijf of woonadres; verifieer met test "Behoefte wordt taak" en dat WIP-limiet en taakomschrijving blijven werken
- [x] 3.3 Pas `DataCleared` aan naar categorie `people` (D10) inclusief koppelingen en behoeftetaken; verifieer met een aangepaste `DataManagementTest`
- [x] 3.4 Werk `WantedBlobs` bij voor foto's per adres; verifieer met de bestaande sync-tests en een test dat een adresfoto gewenst is

## 4. Identiteit (core + app)

- [x] 4.1 Implementeer `member_person_linked` met autorisatie (zelf of beheerder, één hulpverlener per persoon); verifieer met tests voor koppelen, ontkoppelen door beheerder en geweigerde koppeling door een ander lid
- [x] 4.2 Voeg "Dit ben ik" toe op het persoonsscherm en koppelen/ontkoppelen op het scherm Hulpverleners; verifieer op de emulator dat de koppeling na herstart zichtbaar blijft

## 5. Invoer en schermen (app)

- [x] 5.1 Bouw het invoerformulier (adres zoeken of prikken, "zelfde adres als", familienaam, voornaamvelden, groep, kwetsbaarheden, "Opslaan en volgende"); verifieer op de emulator het scenario "Ledenlijst vooraf invoeren"
- [x] 5.2 Bouw het persoonsscherm met de vier statussen als grote knoppen, behoeften, aanbod, kwetsbaarheden en tijdlijn; verifieer op de emulator dat alle keuzes zichtbaar zijn zonder horizontaal scrollen
- [x] 5.3 Vervang het huisscherm door het adresbezoek (pandveiligheid, per bewoner contact/gezondheid/verblijf, behoeften, "Bezoek afronden", ingeklapte foto's en tijdlijn); verifieer op de emulator het scenario "Bezoek afronden legt contact vast"
- [x] 5.4 Bouw het scherm Mensen met sortering op zorg, snelfilters met aantallen en het filterpaneel (contact nooit/langer dan X uur, gezondheid, verblijf, behoefte, groep, kwetsbaar); verifieer met unit-tests op de filterfunctie en op de emulator "Wie heeft niemand gesproken"
- [x] 5.5 Vervang het tabblad Huizen door Mensen en voeg de kaart "Hoe gaat het met jou?" met "Ik ben in orde" toe voor gekoppelde hulpverleners; verifieer op de emulator het scenario "Hulpverlener meldt zich"
- [x] 5.6 Pas de gevarenzone-labels aan ("Mensen en adressen (met hun taken en foto's)"); verifieer op de emulator dat wissen personen, adressen en koppelingen verwijdert

## 6. Kaart (app)

- [x] 6.1 Vervang de huizenlaag door de afgeleide adreslaag met iconen per bewoondheid, kleur per ernst en getal voor aanwezigen (D9); verifieer op de emulator dat een adres verschijnt bij de eerste bewoner en verdwijnt bij verhuizen
- [x] 6.2 Toon tellingen bij opvang-, verzamel- en EHBO-pins en leid het aantikken naar het gefilterde overzicht Mensen; verifieer op de emulator "Sporthal vult zich"
- [x] 6.3 Laat het Mensen-filter doorwerken op de kaart; verifieer op de emulator dat adressen zonder treffers gedimd worden
- [x] 6.4 Lang drukken op de kaart biedt "Persoon toevoegen op dit adres" in plaats van "Huis toevoegen"; verifieer op de emulator

## 7. Documentatie en specs

- [x] 7.1 Werk `CLAUDE.md` (architectuur: personen en afgeleide adressen) en de helpteksten bij; verifieer door de teksten na te lezen op de emulator en `openspec validate people-centric-community`

## 8. Integratie

- [x] 8.1 Draai `./gradlew test` inclusief de 30-nodes-simulatie met personen en een projectietest met 1000 personen; verifieer dat alles slaagt en de projectie binnen 200 ms blijft op de JVM
- [x] 8.2 Bouw 2.0.0 met `scripts/release.sh major` en speel op de emulator een volledige ronde: tien personen invoeren, twee adressen bezoeken, verblijf in de sporthal, behoefte tot taak, filteren in Mensen; verifieer dat alle stappen werken en de APK in `~/Sync/apps/Apks` staat — gespeeld op de emulator in kleinere vorm: twee personen op een geprikt adres, één bezoek, verblijf in de Sporthal, behoefte als taak, filter op kaart en lijst, gevarenzone

## 8b. Aanvullingen na gebruik (2.1.x)

- [x] 8b.1 Nieuw formulier "Persoon" opent leeg: bewaarde invoer van schermen die van de stack zijn gehaald vergeten; verifieer door twee families na elkaar in te voeren
- [x] 8b.2 Behoefte verwijderen (`need_removed`) met de bijbehorende taak; verifieer met `PeopleTest`
- [x] 8b.3 Zelfregistratie "Wie ben jij?" na aanmaken en toetreden, met opzoeken op naam (`NameParser.matches`) en invoer van het eigen gezin; verifieer met `PeopleTest` en op de emulator
- [x] 8b.4 Notificatie "Hoe gaat het met jou?" bij een verouderde eigen status, met actie "Ik ben in orde"; verifieer op de emulator — geverifieerd met de klok 7 uur vooruit: notificatie verschijnt, "Ik ben in orde" erin legt gezond en zelf-contact vast en de notificatie verdwijnt
- [x] 8b.5 Hoofdkwartier (`headquarters_set`) bij het aanmaken en in de instellingen, met eigen kaarticoon; verifieer met `PeopleTest` en op de kaart — ingesteld via Instellingen op de emulator; het HQ-icoon met naam staat op de kaart
- [x] 8b.6 Label en filter "Hulpverlener" in Mensen; verifieer met `PeopleFilterTest`
- [x] 8b.7 Na toetreden eerst een laadbalk voor de eerste synchronisatie (`SessionProgress.eventsExpected`/`eventsComplete`, `Repository.initialSyncPending`); "Wie ben jij?" pas daarna; verifieer met `SyncSessionTest` en op twee toestellen — geverifieerd op Pixel 9 Pro XL (coordinator) en Pixel Tablet (2.2.0): na het scannen eerst "Gegevens ophalen" met voortgang, na 41 events via Wi-Fi Aware pas "Wie ben jij?"
- [x] 8b.8 (2.3.0) Melding "Bluetooth staat uit" met knop "Bluetooth aanzetten" zodra Bluetooth tijdens een inzet uitgaat, ook door een automatisch-uit-optie (GrapheneOS `BluetoothAutoOff`, 10 min zonder verbonden apparaat; de timeout zelf is voor apps niet leesbaar); verifieer op een toestel — geverifieerd op de Pixel 9 Pro XL: melding verschijnt bij uitzetten, verdwijnt bij aanzetten, de knop toont de systeemvraag om Bluetooth aan te zetten
- [x] 8b.9 (2.3.0) Scherm Kaartpakketten ververst de voortgang tijdens het ontvangen (elke 2 s zolang een actief pakket onvolledig is); verifieer dat de percentages oplopen — geverifieerd op de Pixel Tablet bij toetreden via Bluetooth: overzicht liep live op van 25% naar 75% in een minuut zonder het scherm opnieuw te openen
- [x] 8b.10 (2.3.1) Draaien van het scherm laat getoonde QR-codes (netwerk-QR, uitnodiging, eigen wifi-netwerk) staan: `MainActivity` vangt rotatie en schermgrootte zelf op in plaats van opnieuw te starten; verifieer op een toestel — geverifieerd op de Pixel 9 Pro XL: netwerk-QR blijft na landscape en terug

## 9. Overgenomen uit `add-disaster-coordination-app` en herbeoordeeld

Deze taken stonden open in de vorige change. Omdat het datamodel in 2.0.0 ingrijpend verandert, worden ze één keer
uitgevoerd op de 2.0.0-build in plaats van op 1.x. Transporttests (LAN, Bluetooth, Wi-Fi Aware) zijn inhoudelijk
ongewijzigd, want het sync-protocol verandert niet; tests die communitydata controleren zijn herschreven voor personen
en adressen. Alles vraagt twee of meer echte telefoons.

- [x] 9.3 (nieuw) Offline invoer op twee toestellen: beide voeren een bewoner in op hetzelfde adres uit de adresindex, met elk een eigen kaartpakket; verifieer na synchronisatie één adres met twee bewoners en één icoon op beide toestellen — geverifieerd op twee toestellen (Pixel 9 Pro XL, Pixel Tablet, 2.2.0), beide met inzet gestopt een bewoner op Melkweg 5 ingevoerd; na Bluetooth-sync één adres "Familie Jansen" met 2 bewoners en één icoon op beide kaarten. Niet getest: elk toestel met een zelf gedownload kaartpakket (de tablet had het pakket via sync gekregen)
- [x] 9.4 (was 17.1, herschreven) Toetreden: een nieuw toestel scant de uitnodiging, ontvangt via synchronisatie alle personen, adressen en taken, en de app vraagt de nieuwe hulpverlener "Wie ben jij?" zodra de community binnen is; hij vindt zichzelf op naam (door de coordinator ingevoerd) en koppelt met "Dit ben ik", of voert zichzelf en zijn gezin in; verifieer dat het overzicht Mensen en de kaart gelijk zijn aan het andere toestel — geverifieerd: de tablet vond "Tessa Tablet" (door de coordinator ingevoerd) en koppelde met "Dit ben ik"; Mensen (3 personen, label Hulpverlener), kaartpakket en kaarticonen gelijk op beide toestellen
- [x] 9.5 (was 17.2 en 17.3, ongewijzigd) LAN: twee toestellen op een router zonder internet vinden elkaar automatisch en synchroniseren; op een router met client-isolatie werkt verbinden via netwerk-QR en "test verbinding"; verifieer de laatste sync op het synchronisatiescherm — gedeeltelijk (2.3.0): op het bedrijfsnetwerk WRES (WPA2-Enterprise, met internet) vonden de toestellen elkaar na 2,5 min niet automatisch, wel via netwerk-QR: "Verbinding werkt: Wouter Lenaerts", daarna sync "Wifi-netwerk" met 1 event in. Een handmatige peer wordt elke 30 s opnieuw geprobeerd (digest onbekend). Automatisch vinden op een eigen router zonder internet niet apart getest; op verzoek als afgerond beschouwd
- [x] 9.6 (was 17.4 en 17.5, ongewijzigd) Bluetooth: toestellen met gelijke digest verbinden niet, met verschillende digest wel; overdracht van events en een blob van 5 MB; verifieer en noteer de doorvoer — geverifieerd met wifi uit (Pixel 9 Pro XL, Pixel Tablet): bij gelijke digest alleen de geplande locatieverversing (sessies 0 in / 0 uit), na een wijziging direct een sessie met de nieuwe events. Een nieuw toestel kreeg 58 events en het kaartpakket (blobs van 2,9, 8,8 en 9,6 MB; 21,3 MB in totaal) binnen 13 min via Bluetooth: doorvoer minstens ~27 KB/s. Let op: Android 17 (BluetoothAutoOff, `bluetooth_off_timeout` = 10 min) zet Bluetooth uit als er 10 minuten geen apparaat verbonden is, waarna de sync stilvalt
- [x] 9.7 (was 17.6, ongewijzigd) Wi-Fi Aware: twee ondersteunde toestellen synchroniseren zonder router; verifieer de laatste sync met soort Wi-Fi Aware — geverifieerd: Pixel 9 Pro XL ↔ Pixel Tablet zonder router, laatste sync "Wi-Fi Aware" (41 events en het kaartpakket van 21 MB). De eerste poging per sessie faalt vaak met "Aware-datapad niet beschikbaar", de volgende lukt
- [x] 9.8 (was 17.7, ongewijzigd) Een nieuw toestel ontvangt het kaartpakket via Bluetooth en toont het overzicht voordat het detail binnen is; verifieer visueel — geverifieerd met 2.3.0 en wifi uit: een nieuw toestel (Pixel Tablet) kreeg het kaartpakket alleen via Bluetooth; het overzicht (2,9 MB) was compleet terwijl adressen en detail op 0% stonden, en de kaart toonde toen al het overzicht (zonder straatnamen of huisdetail). Overzicht in ~1,5 min, ongeveer 20–30 KB/s
- [x] 9.9 (was 17.8, uitgebreid) Statusupdate-verzoek komt als notificatie bij de hulpverlener en de coordinator ziet ontvangen/beantwoord; daarnaast komt "Ik ben in orde" van een gekoppelde hulpverlener na synchronisatie bij de coordinator aan, zowel vanuit de app als vanuit de notificatie "Hoe gaat het met jou?"; verifieer beide op twee toestellen — geverifieerd op twee toestellen via Bluetooth: "Statusupdate gevraagd" als notificatie op de tablet, bij de coordinator eerst "ontvangen" en na een update "beantwoord"; "Ik ben in orde" kwam zowel vanuit de notificatie (termijn op 1 uur gezet) als vanuit de app bij de coordinator aan ("zelf doorgegeven", Gezond)
- [x] 9.10 (was 17.9, ongewijzigd) Eigen wifi-netwerk: een tweede toestel verbindt via de QR, opent de link en installeert de 2.0.0-APK; verifieer de versie onder Over Rampenhulp — geverifieerd met 2.3.0: de telefoon moest eerst van wifi af (de app legt dat uit), daarna "AndroidShare_4406"; de tablet verbond via de QR in de camera, maar Android sprong terug naar het bekende netwerk met internet tot de gebruiker "AndroidShare" koos en verbonden bleef zonder internet. Daarna download en installatie gelukt, Over Rampenhulp toont 2.3.0
- [x] 9.11 (nieuw) Status opnemen afronden over toestellen heen: hulpverlener A legt contact met Piet vast, hulpverlener B offline met Ria; verifieer dat na synchronisatie de taak "status opnemen" voor dat adres op alle toestellen afgerond is — geverifieerd: telefoon legt contact met Piet vast, tablet met inzet gestopt met Ria; na sync staat "Status opnemen: familie Bakker" op Afgerond
