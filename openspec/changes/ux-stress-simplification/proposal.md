# Proposal

## Why

Tijdens een ramp gebruiken gestreste mensen de app; ze lezen slecht en tikken onnauwkeurig. Uit een UX-analyse (Nielsen-heuristieken, Material 3, WCAG 2.2) blijkt dat de app op cruciale momenten te weinig terugkoppeling geeft, essentiële informatie in kleine grijze tekst verstopt, belangrijke knoppen buiten beeld zet, per ongeluk afmelden of verwijderen toelaat, en bij het opstarten meerdere blokkerende meldingen tegelijk kan tonen. De app moet eenvoudiger en voorspelbaarder worden voordat hij in gebruik gaat.

## What Changes

- **Terugkoppeling na elke actie**: na elke vastgelegde wijziging een korte melding ("✓ Gezien vastgelegd") met "Ongedaan maken" waar dat kan.
- **Vangnet bij verwijderen en afmelden**: markering en hulpaanbod verwijderen en afmelden van een taak krijgen "Ongedaan maken"; afmelden staat niet meer naast afronden.
- **Nieuw tabblad "Nu"** als startscherm: mijn lopende taak (met "Klaar"), mijn eigen status en lokale weerswaarschuwingen.
- **Leesbaarheid**: minimale tekstgrootte, WCAG AA-contrast, korte hints; wat de gebruiker móet weten staat in een gekleurde kaart met icoon in plaats van in grijze kleine tekst.
- **Vaste hoofdactie onderaan** op het taakscherm en het adresbezoek, met duidelijke werkwoorden ("Ik doe dit", "Klaar", "Bezoek afronden").
- **Takenoverzicht van de coordinator**: drie tabbladen (Beoordelen, Open, Bezig); "Mijn" wordt een filter, Klaar en Logboek gaan naar een menu. De knop voor een nieuwe taak krijgt een label.
- **Prioriteit en status niet alleen in kleur**: prioriteit in woorden met icoon in plaats van P1–P5; een legenda bij de kaart.
- **Eén melding tegelijk** bij het openen; de telefooncontrole (Bluetooth, wifi, locatie, batterij) en "inzet gestopt" worden een opvallende statusbalk met een checklist in plaats van een lange dialoog.
- **Aanraakdoelen van minimaal 48dp** en schermen die goed werken met grote systeemletters.
- **Eén woordenlijst**: overal "gemeenschap" (niet "community") en "coordinator" (niet "beheerder"); technisch jargon wordt vervangen door gewone woorden (voorstel in design.md).
- **Gemeenschap aanmaken als wizard** in stappen in plaats van één lang formulier.
- **Adresbezoek**: per bewoner een expliciete keuze "Aangetroffen" / "Niet thuis" in plaats van de omgekeerde checkbox "niet aangetroffen".
- **Meer-tab** op gebruiksfrequentie geordend.
- **Persoon invoeren**: één hoofdknop "Opslaan" en een tweede knop "+ Nog iemand invoeren".

Buiten deze change: een knop "+ Melden" op de kaart (blijft voorlopig lang indrukken) en een andere bediening voor de statuskeuze (de dropdown blijft); beide staan als open vraag in design.md.

Geen eventtypes of velden worden hernoemd: de rol `ADMIN` en eventnamen blijven, alleen de labels in de UI veranderen. Het sync-protocol verandert niet.

## Capabilities

### New Capabilities
- `app-usability`: app-brede afspraken voor gebruik onder stress — terugkoppeling en ongedaan maken, startscherm "Nu", leesbaarheid, aanraakdoelen, één blokkerende melding tegelijk, woordenlijst, vaste hoofdactie, kleur nooit als enige drager van betekenis, volgorde van de Meer-tab.

### Modified Capabilities
- `households`: adresbezoek met expliciete keuze aangetroffen/niet thuis en een vaste knop "Bezoek afronden".
- `task-coordination`: taakeigenschappen voor de coordinator (naam), indeling van het coordinatoroverzicht, prioriteit in woorden, aanmelden/afmelden met andere labels en ongedaan maken.
- `community-identity`: gemeenschap aanmaken als wizard; rol heet "coordinator" in de UI.
- `map-markers`: markering verwijderen met ongedaan maken.
- `peer-sync`: telefooncontrole als statusbalk met checklist; zichtbare melding als de inzet gestopt is.
- `people`: snelle invoer met hoofdknop "Opslaan" en "+ Nog iemand invoeren".

## Impact

- UI (`app/src/main/java/.../ui`): `AppRoot` (tabbladen, statusbalk, volgorde van meldingen), nieuw `NowTab`, `TasksScreen`, `AddressScreen`, `PersonScreen`, `PeopleScreen`, `PeopleWidgets`, `Onboarding`, `RadioCheck`, `MapTab` (legenda, aanraakdoelen), `MarkerScreens`, `Widgets`/`Common` (gedeelde Snackbar met ongedaan maken, tekststijlen), `Theme`.
- `core/domain/Labels` (prioriteit, rol, taakstatus, woordenlijst); tests voor labels en eventuele ongedaan-maken-events.
- Ongedaan maken legt een nieuw event vast dat de vorige waarde terugzet (geen nieuw eventtype nodig waar een bestaand event de oude waarde kan zetten); waar een nieuw eventtype nodig is, negeren oudere versies het.
- Helptekst (`HelpScreen`) en CLAUDE.md-terminologie bijwerken. Versie: MINOR.
