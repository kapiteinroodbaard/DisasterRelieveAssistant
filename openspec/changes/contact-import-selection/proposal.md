# Proposal

## Why

Een coordinator kan honderden of duizend contacten hebben, terwijl er maar zo'n honderd leden bij horen. De huidige controlelijst toont alles, staat standaard helemaal aangevinkt, heeft geen zoekveld en lijkt niet alfabetisch. Daardoor is het uitzoeken van de juiste mensen traag en foutgevoelig. De leden hebben vrijwel altijd een thuisadres in de contacten en de rest niet; dat is een goed filter.

## What Changes

- Standaard is **niets** geselecteerd; de coordinator vinkt zelf aan wie geïmporteerd moet worden (nu: alles aangevinkt, uitvinken).
- Nieuw zoekveld op naam. Zoeken doorzoekt álle contacten, ook die zonder thuisadres, en verliest de selectie niet.
- De filterchips `Alle / Te doen / Gereed` worden `Met adres / Alle / Geselecteerd (n)`. Zonder zoekopdracht toont de lijst standaard alleen contacten met een thuisadres.
- Knoppen "Selecteer zichtbare" en "Wis selectie".
- De lijst is alfabetisch op achternaam (zonder acht te slaan op hoofdletters en accenten); contacten zonder achternaam staan op voornaam tussen de rest.
- "Importeer gereed (N)" slaat alleen de geselecteerde regels op die klaar zijn; de status (gevonden / controleren / niet gevonden) blijft per regel zichtbaar.
- De adresindex wordt alleen doorzocht voor contacten die in beeld komen of geselecteerd zijn, niet meer voor alle contacten bij het openen. Het scherm opent daardoor sneller.

Geen wijziging aan eventtypes, sync of opslag: het blijft `PersonAdded` per geïmporteerd contact.

## Capabilities

### New Capabilities

### Modified Capabilities
- `people`: nieuwe requirement "Contactlijst doorzoeken en selecteren" (zoeken, filter, sortering, selectie) en de requirement "Controlelijst bij importeren" wordt aangepast van uitvinken naar aanvinken.

## Impact

- `app/.../ui/ContactImportScreen.kt`: selectiestaat (`selected` i.p.v. `unchecked`), zoekveld, chips, knoppen, lazy matching.
- `app/.../data/ContactImporter.kt`: sortering in `Contacts.read`, lazy `ContactMatcher`.
- `core/.../domain/ContactImport.kt`: sorteer- en zoeksleutel (pure Kotlin, unit-testbaar).
- `openspec/specs/people/spec.md` via delta. Geen nieuwe afhankelijkheden.
