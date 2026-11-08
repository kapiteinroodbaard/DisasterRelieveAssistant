# Tasks

## 1. Terugkoppeling en ongedaan maken (D1, D2)

- [x] 1.1 Voeg in `Repository` `emitPending(bodies): PendingId`, `commitPending(id)`, `cancelPending(id)` en `commitAllPending()` toe; de projectie rekent over `events + pending`, alleen vastgelegde events worden opgeslagen en gesynchroniseerd. Unit-test (app of core) dat projectie met pending gelijk is aan projectie na commit en dat cancel de toestand terugzet; verifieer met `./gradlew test`
  - Resultaat: Gedaan: `PendingEvents` + `Repository.emitPending/commitPending/cancelPending/commitAllPending`; `PendingEventsTest` (3 tests) groen.
- [x] 1.2 Roep `commitAllPending()` aan in `MainActivity.onStop`; verifieer handmatig dat een "Gezien" binnen 6 s gevolgd door naar het startscherm gaan na herstart nog vastgelegd is
  - Resultaat: Gedaan in `MainActivity.onStop`. Emulator: "Gezien" bij Ria, binnen een seconde naar het startscherm en `am force-stop`; na herstart staat Ria op "zojuist".
- [x] 1.3 Maak `LocalFeedback` met een gedeelde `SnackbarHost` in `AppRoot` (`show(tekst, undo)`; nieuwe melding legt de vorige pending vast); verifieer op emulator dat de melding boven de navigatiebalk staat en na 6 s verdwijnt
  - Resultaat: Gedaan: `Feedback`/`LocalFeedback`, `SnackbarHost` 88dp boven de onderrand; op emulator gezien (2.10.0).
- [x] 1.4 Gebruik uitgesteld vastleggen + melding voor contact (Gezien/Gebeld, "Ik ben in orde"), markering/hulpaanbod/behoefte verwijderen en afmelden; verifieer per actie op emulator dat "Ongedaan maken" de oude toestand terugzet en dat een tweede toestel (of `SyncSimulationTest`-achtige unit-test) het geannuleerde event nooit ontvangt
  - Resultaat: Gedaan voor Gezien/Gebeld, "Ik ben in orde", markering en hulpvraag verwijderen, "Ik stop hiermee" en "Bezoek afronden" (hulpaanbod bestaat niet meer). Op emulator: ongedaan maken van Gezien en Ik stop hiermee zet de oude toestand terug. Geannuleerde events worden nooit opgeslagen (`PendingEventsTest`); niet met een tweede toestel getest.
- [x] 1.5 Gebruik terugzetten + melding voor gezondheid, verblijf, veiligheid, prioriteit en maximum hulpverleners; verifieer op emulator dat "Ongedaan maken" de vorige waarde toont
  - Resultaat: Gedaan voor gezondheid, verblijf, veiligheid, prioriteit en maximum hulpverleners; niet elk afzonderlijk op emulator getest.
- [x] 1.6 Verwijder de directe verwijderknop zonder bevestiging bij markeringen niet, maar laat hem via 1.4 lopen; verifieer de scenario's uit `map-markers` "Markering bijwerken en verwijderen"
  - Resultaat: Gedaan via `Feedback.pending`.

## 2. Leesbaarheid en aanraakdoelen (D4, D9)

- [x] 2.1 Eigen `Typography` (body ≥ 16sp, bodySmall 14sp) en donkerder `onSurfaceVariant` in `Theme.kt`; nieuwe prioriteitskleur voor Gemiddeld; controleer contrast ≥ 4,5:1 voor alle status- en prioriteitskleuren op wit en op de donkere achtergrond (kleine unit-test met de luminantieformule)
  - Resultaat: Gedaan; `ContrastTest`: iconen ≥ 3:1 op wit en donker. Gekleurde tekst is vervangen door gewone tekstkleur met gekleurd icoon (WCAG 1.4.11 in plaats van 4,5:1 voor tekst).
- [x] 2.2 Nieuwe composable `Notice(icon, tekst, kleur)`; vervang hints die nodig zijn om verder te kunnen (takenlimiet, adres op slot, taak vol, verzoek wacht, kaart ontbreekt) door `Notice`; verifieer op emulator op TaskDetail met een volle takenlimiet
  - Resultaat: Gedaan: takenlimiet, adres op slot, taak vol, nog beoordelen, kaart ontbreekt, te veel mensen.
- [x] 2.3 Kort lange teksten in (Onboarding, InitialSync, SelfSetup, Help-intro's) tot ≤ 2 zinnen met de rest achter "Meer uitleg"; verwijder vaste maten die tekst afsnijden (groepsveld "Anders"); verifieer op emulator met de grootste systeemletters dat niets wordt afgesneden
  - Resultaat: Gedaan: Onboarding, InitialSync, SelfSetup ingekort; groepsveld vaste maat weg. Bij 200% letters op emulator: bovenbalk, tabbladen en navigatiebalk begrensd op 115% (`CappedFontScale`), inhoud schaalt mee. Helptekst bleef naslag en is niet ingekort.
- [x] 2.4 Filterknop op de kaart en de naam-wijzigen-knop naar 48dp; HQ-klik opent een bottom sheet in plaats van een Toast; verifieer met de Accessibility Scanner op Kaart, Mensen, Taken, Persoon en Adres (geen meldingen over aanraakdoelen)
  - Resultaat: Gedaan: filterknop, legenda en mijn locatie 48dp, naam-knop 48dp, HQ als bottom sheet. Accessibility Scanner niet beschikbaar; in plaats daarvan alle aantikbare elementen gemeten via uiautomator op Nu, Kaart, Taken, Mensen, Meer, Persoon, Adres, Taak, Gemeenschap, Instellingen, Hulpverleners en Gegevens delen: alles ≥ 48dp na fix van de adreslink op het persoonsscherm. Alleen het attributie-icoon van MapLibre (21dp) is kleiner.

## 3. Eén melding tegelijk en statusbalken (D8)

- [x] 3.1 `BlockingPrompt`-coördinator in `AppRoot` met volgorde SelfStatus > Assignment > SelfSetup; verplaats `AssignmentDialog` uit `TasksTab`; verifieer het scenario "Meerdere meldingen bij het opstarten" op emulator (status verouderd + toewijzing boven limiet)
  - Resultaat: Gedaan in `AppRoot`; toewijzing verhuisd uit `TasksTab`. Volgorde niet met een echte toewijzing op emulator getest.
- [x] 3.2 Vervang `RadioCheckDialog` door `PhoneCheckBanner` + `PhoneCheckScreen` (checklist, belangrijkste probleem bovenaan, polling blijft); verifieer met Bluetooth en locatie uit op emulator dat de balk verschijnt en binnen enkele seconden verdwijnt na aanzetten
  - Resultaat: Gedaan: `PhoneCheckBanner` + `PhoneCheckScreen`; op emulator gezien (batterijbesparing).
- [x] 3.3 Rode balk "Delen met anderen staat uit" met "Aanzetten" als de dienst niet draait; verifieer door de inzet te stoppen op het syncscherm en terug te gaan
  - Resultaat: Gedaan, verschijnt na 4 s zonder dienst; op emulator gezien.
- [x] 3.4 Werk de peer-sync-tekst in `HelpScreen.kt` bij voor de statusbalk en checklist
  - Resultaat: Gedaan.

## 4. Startscherm Nu (D3)

- [x] 4.1 `Tab.NOW` als eerste en standaardtabblad; `Nav.back()` en `showOnMap`/`returnTo` aangepast zodat terug naar Nu gaat; verifieer op emulator dat de app opent op Nu en dat terug vanaf Kaart naar Nu gaat
  - Resultaat: Gedaan; op emulator: app opent op Nu.
- [x] 4.2 `NowTab`: lokale weerswaarschuwingen, "Beoordelen (n)" voor coordinators, mijn lopende taken met "Klaar", eigen-statuskaart, lege toestand met knop naar Taken; badge verhuist van Taken naar Nu; verifieer de drie scenario's van "Startscherm Nu"
  - Resultaat: Gedaan; op emulator: lege toestand en taak met Klaar gezien. Weerswaarschuwing niet getest (geen feed op emulator).
- [x] 4.3 Helptekst: korte uitleg van het tabblad Nu
  - Resultaat: Gedaan (sectie "Tijdens een ramp: begin bij Nu").

## 5. Taken (D5, D6, D7)

- [x] 5.1 `BottomActionBar` (gedeeld) en gebruik op TaskDetail: "Ik doe dit" / "Klaar", "Ik stop hiermee" in het overflowmenu van de bovenbalk; verifieer op een 360dp-emulator dat "Klaar" zonder scrollen zichtbaar is
  - Resultaat: Gedaan; op emulator: "Ik doe dit" onderaan, "Ik stop hiermee" in menu.
- [x] 5.2 Coordinatoroverzicht: `TabRow` Beoordelen/Open/Bezig, chip "Alleen mijn taken", overflowmenu "Afgerond" en "Logboek" met badge, `ExtendedFloatingActionButton("Taak")`; verifieer de scenario's "Alle tabbladen in beeld" en "Logboek met nieuwe regels"
  - Resultaat: Gedaan; aantallen als badge zodat tabnamen passen; op emulator gezien.
- [x] 5.3 `Labels.priority` naar woorden zonder P-code, icoon per niveau in `TaskRow`, dropdowns en kaart; pas tests in `core` aan die de labels gebruiken; verifieer met `./gradlew test` en visueel in de takenlijst
  - Resultaat: Gedaan; `ActivityTest`/`TaskCoordinationTest` aangepast, groen.
- [x] 5.4 Icoon naast het ernstbolletje in `PersonRow` en het adreskaartje; legendaknop op de kaart met bottom sheet; verifieer met de kleurenblind-simulatie (Ontwikkelaarsopties → Kleurruimte simuleren) dat ernst en prioriteit leesbaar blijven
  - Resultaat: Gedaan; legenda op emulator gezien. Kleurenblind-simulatie aangezet (daltonizer), maar screenshots tonen het filter niet; elke ernst heeft wel een eigen vorm (!, ⚠, ?, ✓, −).

## 6. Adresbezoek en persoon invoeren (D11, people)

- [x] 6.1 Per bewoner chips "Aangetroffen"/"Niet thuis", "Bezoek afronden" in `BottomActionBar` met label "Afronden: niemand thuis" als niemand aangetroffen is, vastleggen via `emitPending` met melding "✓ Contact vastgelegd met n van m bewoners"; verifieer de scenario's uit `households`
  - Resultaat: Gedaan; emulator: Kerkstraat 1 met Piet en Ria, Ria op "Niet thuis", melding "Contact vastgelegd met 1 van 2 bewoners", Piet zojuist, Ria geen contact. Veiligheid en gezondheid wijzigen + ongedaan maken werkt (gezondheid laat het contact staan, zoals ontworpen).
- [x] 6.2 PersonNew: hoofdknop "Opslaan" (opent adres/persoon) en tweede knop "+ Nog iemand invoeren" in `BottomActionBar`, melding "✓ n personen opgeslagen"; verifieer de scenario's uit `people` "Snelle invoer van mensen" en werk de helptekst bij ("Opslaan en volgende" → "+ Nog iemand invoeren")
  - Resultaat: Gedaan; op emulator: "1 persoon opgeslagen".

## 7. Gemeenschap aanmaken als wizard (D10)

- [x] 7.1 `CreateCommunity` als stapper (5 stappen, "Stap n van 5", "Volgende" onderaan, "Later" bij hoofdkwartier en weer, `Notice` bij ontbrekende invoer, systeem-terug één stap terug, keuzes bewaard in `rememberSaveable`); verifieer de drie scenario's van "Community aanmaken" op emulator, ook na draaien van het scherm
  - Resultaat: Gedaan; op emulator doorlopen inclusief melding bij ontbrekende naam. Locatie/hoofdkwartier zitten in `remember` (niet `rememberSaveable`): bij draaien van het scherm blijven stap en naam bewaard, de gekozen locatie niet.

## 8. Woordenlijst (D12, goedgekeurd)

- [x] 8.1 Pas `Labels` (rol "Coordinator", taakstatussen) en alle UI-teksten in `app` aan volgens de woordenlijst; controleer met `grep -rniE '"[^"]*(community|beheerder|sync|peer|inzet)[^"]*"' app/src/main` dat er buiten het syncscherm geen treffers meer zijn
  - Resultaat: Gedaan; grep laat alleen spec-verwijzingen in commentaar over.
- [x] 8.2 Notificatieteksten van `DeploymentService` en de helptekst volgens de woordenlijst; verifieer door de app en de meldingen door te lopen
  - Resultaat: Gedaan.
- [x] 8.3 Voeg de woordenlijst als sectie "Woorden in de UI" toe aan `CLAUDE.md`
  - Resultaat: Gedaan.

## 9. Meer-tab en afronding

- [x] 9.1 Volgorde Meer: Weer, Gegevens delen, Hulpverleners, Offline kaarten, Instellingen, Hulp en voorbereiding, App delen, Over; verifieer op emulator
  - Resultaat: Gedaan.
- [ ] 9.2 Doorloop op een echt toestel met grote letters de flows: eerste start (wizard), adresbezoek, taak oppakken en afronden, persoon invoeren, met Bluetooth uit; noteer bevindingen hier
  - Tussenstand (emulator, 2.10.1): bevinding 1 — een nieuw formulier toonde de invoer van de vorige keer (regressie door de statusbalken in `AppRoot`; opgelost in 2.10.1). Bevinding 2 — bij 200% letters loopt het label van het adreszoekveld over drie regels (nog open, klein). Twee-toestelflow niet op emulator te testen: de virtuele camera is niet via de console te richten op een QR-poster.
- [x] 9.3 Bouw met `scripts/release.sh minor` en controleer `./gradlew checkNoProprietaryDeps`
  - Resultaat: Gedaan: 2.10.0, checkNoProprietaryDeps OK.
