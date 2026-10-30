# Tasks

## 1. Groep optioneel (groep 0 = geen groep)

- [x] 1.1 Projectie en geschiedenisnotitie in `core` behandelen groep 0 als "geen groep" (notitie "toegevoegd (Geen groep, …)"); verifieer met een test in `PeopleTest` die een persoon met groep 0 toevoegt en later naar Groep 2 bewerkt
- [x] 1.2 `PeopleFilter` ondersteunt "Zonder groep" (filterwaarde 0) naast de bestaande groepen; verifieer met `PeopleFilterTest`
- [x] 1.3 Compatibiliteit: een `person_added` met `group = 0` wordt door de bestaande decoder gelezen zonder fout; verifieer met een serialisatietest die een event met groep 0 encodeert en decodeert
- [x] 1.4 UI: "Geen groep" in Mensen, Persoon, zelfregistratie en takenlijst; filterchip "Zonder groep" in Mensen; keuze "geen" in het invoerformulier en in Persoon bewerken; laatst gekozen groep mag "geen" zijn; verifieer op de emulator door een persoon zonder groep in te voeren, te filteren en daarna een groep toe te kennen

## 2. Adres parseren, matchen en ontdubbelen (core)

- [x] 2.1 `ContactAddress.parse` splitst "Straat Nr, Plaats" in straat, huisnummer (met toevoeging zoals `122a`, `122-1`, `122 A`) en plaats, en geeft niets terug zonder huisnummer; verifieer met unit-tests voor gangbare en afwijkende vormen (geen komma, extra spaties, meerdere komma's)
- [x] 2.2 `AddressMatch.classify` bepaalt gevonden / controleren / niet gevonden uit het geparste adres en een lijst indexkandidaten volgens design D3; verifieer met unit-tests voor één treffer, afwijkende plaats, meerdere treffers en geen treffer
- [x] 2.3 Ontdubbelfunctie: een regel is dubbel als in `CommunityState` een persoon met dezelfde genormaliseerde voor- en achternaam op dezelfde adressleutel woont, of als een eerdere regel in dezelfde import hetzelfde is; verifieer met unit-tests (hoofdletters en accenten, ander adres is geen dubbel)
- [x] 2.4 Sleutel van een geïmporteerd indexadres is gelijk aan die van een handmatig gekozen adres; verifieer met een test die beide routes voor hetzelfde indexadres vergelijkt

## 3. Contacten lezen en onthoudtabel (app)

- [x] 3.1 `READ_CONTACTS` in het manifest en een contactenlezer via `ContactsContract.Data` (voornaam, achternaam, eerste thuisadres; contacten zonder naam overgeslagen); verifieer met een instrumented test op de emulator die enkele testcontacten aanmaakt en de gelezen velden controleert
- [x] 3.2 Onthoudtabel (genormaliseerde contactadrestekst → `AddressRef`) als JSON-bestand in de app-opslag, gewist bij "data wissen"; verifieer met een instrumented test die schrijft, opnieuw leest en na wissen leeg is
- [x] 3.3 Matchen per contact: eerst de onthoudtabel, daarna `AddressIndex.search` met `AddressMatch.classify`, op de achtergrond met voortgang; verifieer met een instrumented test op een kleine adresindex dat "Houtweg 122, Assen" gevonden wordt

## 4. Importscherm

- [x] 4.1 Menu-item "Mensen importeren" onder Meer, alleen voor beheerders; scherm vraagt toestemming en weigert zonder actieve adresindex met uitleg; verifieer op de emulator als beheerder en als hulpverlener, met en zonder kaartpakket
- [x] 4.2 Controlelijst met per regel naam, contactadres, status en gevonden adres, filters alle / te doen / gereed, en uitvinken; verifieer op de emulator met testcontacten in elke status
- [x] 4.3 Oplossen per regel: "Adres kiezen" (`AddressPickerDialog`), "Op kaart prikken" (kaartdialoog met vizier en labelveld voorgevuld met het contactadres) en "Klopt" bij controleren; elke keuze komt in de onthoudtabel; verifieer op de emulator dat een opgeloste regel gereed wordt en een huisgenoot met hetzelfde contactadres vanzelf mee-oplost
- [x] 4.4 "Importeer gereed (N)" schrijft per gereed, aangevinkte regel een `PersonAdded` met groep 0 via één `emitAll`; daarna staan die regels op "staat al in Mensen"; verifieer op de emulator dat de personen in Mensen staan met "Geen groep" en dat een tweede import alleen nieuwe contacten aanbiedt

## 5. Integratie

- [x] 5.1 Bouw met `scripts/release.sh minor` en importeer op een echt toestel minstens 20 contacten in het formaat "Straat Nr, Plaats", waarvan enkele met afwijkende plaats of onbekend adres; verifieer dat huisgenoten op één adres met één icoon staan en dat de import na synchronisatie op een tweede toestel met 2.3.x (oudere versie) leesbaar is — uitgevoerd met 2.6.0 op de Pixel 9 Pro XL met de bestaande contacten (op verzoek geen testcontacten aangemaakt, dus 17 in plaats van 20): van 722 contacten waren er 17 gereed, in wisselende notaties (met en zonder komma, met postcode, kleine letters) en met een afwijkende plaats (Roswinkel); adressen buiten het kaartgebied (Lochem, Deventer, Zwolle, Nieuw Dordrecht) bleven "Niet gevonden in de adresindex". Na "Importeer gereed (17)" stonden 21 contacten in Mensen; twee huisgenoten op Ruinerbrink 6 delen één adres en één taak "status opnemen". Na synchronisatie (Wi-Fi Aware) stond de import op de Pixel Tablet (28 mensen). De controle met een 2.3.x-toestel is niet gedaan: beide toestellen draaien al 2.6.0 en terugzetten zou de appdata wissen; de wire-compatibiliteit van groep 0 is gedekt door de unit-tests
