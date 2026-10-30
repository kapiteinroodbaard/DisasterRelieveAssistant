# Design

## Context

Zie proposal.md (Why) en `specs/people/spec.md` voor het gedrag. Relevante bestaande stukken:

- Personen ontstaan via `PersonAdded(personId, givenName, familyName, group: Int, vulnerabilities, address: AddressRef?)`;
  `group` is in `PersonAdded` en `PersonUpdated` een verplicht `Int`. De projectie wordt bij elke wijziging volledig
  herberekend; `Repository.emitAll` schrijft meerdere events en projecteert één keer.
- Een indexadres krijgt zijn sleutel uit `AddressKeys.fromIndex(street, number, postcode, city)` met de postcode uit
  OSM; een geprikt adres krijgt `AddressKeys.pinned()` (willekeurig). De adresindex (`AddressIndex`, SQLite FTS4) zit in
  de actieve kaartpakketten en zoekt op prefixen van straat, huisnummer, postcode en plaats.
- Het invoerformulier gebruikt `AddressPickerDialog` (bestaande adressen en de index); prikken gaat nu via een
  lange tik op de kaart. Rollen (beheerder) komen uit de projectie.

## Goals / Non-Goals

**Goals:**
- Geïmporteerde personen zijn niet te onderscheiden van met de hand ingevoerde: zelfde events, zelfde adressleutels.
- Parseer-, match- en ontdubbellogica is pure Kotlin in `core` en met unit-tests afgedekt.
- Een import van ~300 contacten blijft vlot: één projectie per importactie, matchen zonder merkbare wachttijd.

**Non-Goals:**
- Synchroniseren met contacten (wijzigingen of verwijderingen in contacten doorvoeren).
- Andere contactvelden dan naam en thuisadres; contacten met meerdere personen splitsen.

## Decisions

### D1. "Geen groep" als groep 0 in het bestaande veld
`group = 0` betekent geen groep; het veld blijft een verplichte `Int`. Oudere 2.x-toestellen lezen het event gewoon (ze
tonen hooguit "Groep 0"), dus dit is een MINOR-versie. Nieuwe versies tonen "Geen groep" (lijst, persoon, zelfregistratie,
geschiedenisnotitie), het groepfilter krijgt de chip "Zonder groep" (filterwaarde 0) en het formulier de keuze "geen".
De instelling "laatst gekozen groep" mag 0 zijn.
- *Alternatief*: `group: Int?` met `null`. Afgewezen: oudere versies falen bij het decoderen, dus MAJOR en een
  gebroken sync tussen versies.

### D2. Contacten lezen via `ContactsContract.Data`
Eén query op `Data` voor `StructuredName` (`GIVEN_NAME`, `FAMILY_NAME`) en `StructuredPostal` met `TYPE = HOME`
(`FORMATTED_ADDRESS`, met `STREET` + `CITY` als terugval), gegroepeerd per `CONTACT_ID`. Contacten zonder voor- en
achternaam worden niet getoond; contacten zonder thuisadres wel (status "geen thuisadres"). Bij meerdere
thuisadressen telt het eerste. `READ_CONTACTS` wordt gevraagd met de standaard runtime-toestemming bij het openen van
het importscherm; weigeren toont uitleg en een knop naar de app-instellingen.
- *Alternatief*: de contactkiezer (`ACTION_PICK`) zonder permissie. Afgewezen: één contact per keer, niet bruikbaar
  voor honderden leden.

### D3. Adres parseren en matchen in `core`
`ContactAddress.parse("Houtweg 122a, Assen")` splitst op de laatste komma in straat+huisnummer en plaats, en daarna
het huisnummer (cijfers met optionele toevoeging, bijv. `122a`, `122-1`, `122 A`) van de straat. Matchen gebeurt in
twee stappen: de app zoekt kandidaten met `AddressIndex.search("<straat> <nummer>")`; een pure functie
`AddressMatch.classify(parsed, kandidaten)` houdt alleen kandidaten met gelijke genormaliseerde straat en huisnummer
(kleine letters, zonder accenten, spaties en streepjes; "kerkstr." is niet "kerkstraat", net als handmatig zoeken) en
bepaalt de status:

```
gelijke straat+nr:  0         -> NIET_GEVONDEN
                    1, plaats gelijk       -> GEVONDEN
                    1, plaats anders       -> CONTROLEREN
                    >1, precies 1 met plaats gelijk -> GEVONDEN
                    >1, anders             -> NIET_GEVONDEN (kiezen)
geen thuisadres                            -> GEEN_ADRES
```

De `AddressRef` van een treffer wordt gemaakt zoals het invoerformulier dat doet (`AddressKeys.fromIndex` met de
postcode uit de index, label en positie uit de index), zodat de sleutel identiek is.
- *Alternatief*: een eigen sleutel uit straat/nummer/plaats van het contact. Afgewezen: die wijkt af van de
  postcodesleutel uit de index, waardoor dezelfde woning twee adressen zou worden.

### D4. Ontdubbelen op naam en adressleutel
Een regel is "staat al in Mensen" als in de projectie een persoon bestaat met dezelfde genormaliseerde voor- en
achternaam (zoals `NameParser` normaliseert: kleine letters, zonder accenten) op dezelfde adressleutel. De controle
draait opnieuw zodra een regel een adres krijgt, en ook binnen de lijst zelf (twee identieke contacten worden één
persoon). Personen zonder adres worden niet als dubbel herkend; dat kan niet voorkomen bij een import, omdat elke
geïmporteerde regel een adres heeft.

### D5. Opgeloste adressen lokaal onthouden
Een met de hand gekozen indexadres, een geprikt adres of een bevestigde "controleren"-treffer wordt opgeslagen als
genormaliseerde contactadrestekst → `AddressRef` (sleutel, label, positie) in een JSON-bestand in de app-opslag van het
toestel. Bij een volgende import gaat deze tabel vóór het matchen in de index. Zo krijgen huisgenoten en een herhaalde
import hetzelfde (ook geprikte) adres, en werkt ontdubbelen (D4) ook bij geprikte adressen. De tabel wordt niet
gesynchroniseerd en verdwijnt bij "data wissen".
- *Alternatief*: de contactadrestekst als veld in het event. Afgewezen: nieuw eventveld voor een lokaal hulpmiddel, en
  de tekst zou naar alle leden gaan.

### D6. Importscherm en opslaan
Nieuw scherm `Screen.ContactImport` onder Meer (alleen zichtbaar voor beheerders). Het scherm controleert eerst of er
een actieve adresindex is (anders uitleg, zie spec). De lijst toont per regel naam, contactadres, status en het
gevonden adres; acties: "Adres kiezen" (`AddressPickerDialog`, index en bestaande adressen), "Op kaart prikken" (een
kaartdialoog met middelpunt-vizier en labelveld, label voorgevuld met het contactadres) en "Klopt" bij controleren.
Filters bovenaan: alle / te doen / gereed. "Importeer gereed (N)" maakt per gereed, aangevinkte regel een `PersonAdded`
met `group = 0` en schrijft ze met één `emitAll`. Na het opslaan worden de regels opnieuw beoordeeld (ze staan dan op
"staat al in Mensen").

## Risks / Trade-offs

- [Contactadressen in een afwijkend formaat (geen komma, postcode erin, "Kerkstr.")] → status "niet gevonden" en met de
  hand oplossen; de onthoudtabel voorkomt dubbel werk. Unit-tests dekken de gangbare varianten.
- [OSM-plaatsnaam wijkt af van wat mensen schrijven (dorp vs. gemeente)] → status "controleren" met één tik "Klopt".
- [Namen en adressen van leden komen op elk toestel] → zoals bij handmatige invoer; alleen naam en thuisadres worden
  gelezen, telefoonnummers nooit. De app vraagt de contactentoestemming alleen bij de import.
- [Naamgenoten op hetzelfde adres (vader en zoon met dezelfde naam)] → worden als één persoon gezien; zeldzaam, de
  coordinator voegt de tweede met de hand toe.
- [Grote import op een traag toestel] → één `emitAll`, matchen in de achtergrond met voortgang.

## Migration Plan

Geen datamigratie. MINOR-versie: oudere 2.x-toestellen blijven synchroniseren; personen zonder groep tonen daar als
"Groep 0".
