# Tasks

## 1. Groep optioneel (groep 0 = geen groep)

- [ ] 1.1 Projectie en geschiedenisnotitie in `core` behandelen groep 0 als "geen groep" (notitie "toegevoegd (Geen groep, …)"); verifieer met een test in `PeopleTest` die een persoon met groep 0 toevoegt en later naar Groep 2 bewerkt
- [ ] 1.2 `PeopleFilter` ondersteunt "Zonder groep" (filterwaarde 0) naast de bestaande groepen; verifieer met `PeopleFilterTest`
- [ ] 1.3 Compatibiliteit: een `person_added` met `group = 0` wordt door de bestaande decoder gelezen zonder fout; verifieer met een serialisatietest die een event met groep 0 encodeert en decodeert
- [ ] 1.4 UI: "Geen groep" in Mensen, Persoon, zelfregistratie en takenlijst; filterchip "Zonder groep" in Mensen; keuze "geen" in het invoerformulier en in Persoon bewerken; laatst gekozen groep mag "geen" zijn; verifieer op de emulator door een persoon zonder groep in te voeren, te filteren en daarna een groep toe te kennen

## 2. Adres parseren, matchen en ontdubbelen (core)

- [ ] 2.1 `ContactAddress.parse` splitst "Straat Nr, Plaats" in straat, huisnummer (met toevoeging zoals `122a`, `122-1`, `122 A`) en plaats, en geeft niets terug zonder huisnummer; verifieer met unit-tests voor gangbare en afwijkende vormen (geen komma, extra spaties, meerdere komma's)
- [ ] 2.2 `AddressMatch.classify` bepaalt gevonden / controleren / niet gevonden uit het geparste adres en een lijst indexkandidaten volgens design D3; verifieer met unit-tests voor één treffer, afwijkende plaats, meerdere treffers en geen treffer
- [ ] 2.3 Ontdubbelfunctie: een regel is dubbel als in `CommunityState` een persoon met dezelfde genormaliseerde voor- en achternaam op dezelfde adressleutel woont, of als een eerdere regel in dezelfde import hetzelfde is; verifieer met unit-tests (hoofdletters en accenten, ander adres is geen dubbel)
- [ ] 2.4 Sleutel van een geïmporteerd indexadres is gelijk aan die van een handmatig gekozen adres; verifieer met een test die beide routes voor hetzelfde indexadres vergelijkt

## 3. Contacten lezen en onthoudtabel (app)

- [ ] 3.1 `READ_CONTACTS` in het manifest en een contactenlezer via `ContactsContract.Data` (voornaam, achternaam, eerste thuisadres; contacten zonder naam overgeslagen); verifieer met een instrumented test op de emulator die enkele testcontacten aanmaakt en de gelezen velden controleert
- [ ] 3.2 Onthoudtabel (genormaliseerde contactadrestekst → `AddressRef`) als JSON-bestand in de app-opslag, gewist bij "data wissen"; verifieer met een instrumented test die schrijft, opnieuw leest en na wissen leeg is
- [ ] 3.3 Matchen per contact: eerst de onthoudtabel, daarna `AddressIndex.search` met `AddressMatch.classify`, op de achtergrond met voortgang; verifieer met een instrumented test op een kleine adresindex dat "Houtweg 122, Assen" gevonden wordt

## 4. Importscherm

- [ ] 4.1 Menu-item "Mensen importeren" onder Meer, alleen voor beheerders; scherm vraagt toestemming en weigert zonder actieve adresindex met uitleg; verifieer op de emulator als beheerder en als hulpverlener, met en zonder kaartpakket
- [ ] 4.2 Controlelijst met per regel naam, contactadres, status en gevonden adres, filters alle / te doen / gereed, en uitvinken; verifieer op de emulator met testcontacten in elke status
- [ ] 4.3 Oplossen per regel: "Adres kiezen" (`AddressPickerDialog`), "Op kaart prikken" (kaartdialoog met vizier en labelveld voorgevuld met het contactadres) en "Klopt" bij controleren; elke keuze komt in de onthoudtabel; verifieer op de emulator dat een opgeloste regel gereed wordt en een huisgenoot met hetzelfde contactadres vanzelf mee-oplost
- [ ] 4.4 "Importeer gereed (N)" schrijft per gereed, aangevinkte regel een `PersonAdded` met groep 0 via één `emitAll`; daarna staan die regels op "staat al in Mensen"; verifieer op de emulator dat de personen in Mensen staan met "Geen groep" en dat een tweede import alleen nieuwe contacten aanbiedt

## 5. Integratie

- [ ] 5.1 Bouw met `scripts/release.sh minor` en importeer op een echt toestel minstens 20 contacten in het formaat "Straat Nr, Plaats", waarvan enkele met afwijkende plaats of onbekend adres; verifieer dat huisgenoten op één adres met één icoon staan en dat de import na synchronisatie op een tweede toestel met 2.3.x (oudere versie) leesbaar is
