# Tasks

## 1. Terugkoppeling en ongedaan maken (D1, D2)

- [ ] 1.1 Voeg in `Repository` `emitPending(bodies): PendingId`, `commitPending(id)`, `cancelPending(id)` en `commitAllPending()` toe; de projectie rekent over `events + pending`, alleen vastgelegde events worden opgeslagen en gesynchroniseerd. Unit-test (app of core) dat projectie met pending gelijk is aan projectie na commit en dat cancel de toestand terugzet; verifieer met `./gradlew test`
- [ ] 1.2 Roep `commitAllPending()` aan in `MainActivity.onStop`; verifieer handmatig dat een "Gezien" binnen 6 s gevolgd door naar het startscherm gaan na herstart nog vastgelegd is
- [ ] 1.3 Maak `LocalFeedback` met een gedeelde `SnackbarHost` in `AppRoot` (`show(tekst, undo)`; nieuwe melding legt de vorige pending vast); verifieer op emulator dat de melding boven de navigatiebalk staat en na 6 s verdwijnt
- [ ] 1.4 Gebruik uitgesteld vastleggen + melding voor contact (Gezien/Gebeld, "Ik ben in orde"), markering/hulpaanbod/behoefte verwijderen en afmelden; verifieer per actie op emulator dat "Ongedaan maken" de oude toestand terugzet en dat een tweede toestel (of `SyncSimulationTest`-achtige unit-test) het geannuleerde event nooit ontvangt
- [ ] 1.5 Gebruik terugzetten + melding voor gezondheid, verblijf, veiligheid, prioriteit en maximum hulpverleners; verifieer op emulator dat "Ongedaan maken" de vorige waarde toont
- [ ] 1.6 Verwijder de directe verwijderknop zonder bevestiging bij markeringen niet, maar laat hem via 1.4 lopen; verifieer de scenario's uit `map-markers` "Markering bijwerken en verwijderen"

## 2. Leesbaarheid en aanraakdoelen (D4, D9)

- [ ] 2.1 Eigen `Typography` (body ≥ 16sp, bodySmall 14sp) en donkerder `onSurfaceVariant` in `Theme.kt`; nieuwe prioriteitskleur voor Gemiddeld; controleer contrast ≥ 4,5:1 voor alle status- en prioriteitskleuren op wit en op de donkere achtergrond (kleine unit-test met de luminantieformule)
- [ ] 2.2 Nieuwe composable `Notice(icon, tekst, kleur)`; vervang hints die nodig zijn om verder te kunnen (takenlimiet, adres op slot, taak vol, verzoek wacht, kaart ontbreekt) door `Notice`; verifieer op emulator op TaskDetail met een volle takenlimiet
- [ ] 2.3 Kort lange teksten in (Onboarding, InitialSync, SelfSetup, Help-intro's) tot ≤ 2 zinnen met de rest achter "Meer uitleg"; verwijder vaste maten die tekst afsnijden (groepsveld "Anders"); verifieer op emulator met de grootste systeemletters dat niets wordt afgesneden
- [ ] 2.4 Filterknop op de kaart en de naam-wijzigen-knop naar 48dp; HQ-klik opent een bottom sheet in plaats van een Toast; verifieer met de Accessibility Scanner op Kaart, Mensen, Taken, Persoon en Adres (geen meldingen over aanraakdoelen)

## 3. Eén melding tegelijk en statusbalken (D8)

- [ ] 3.1 `BlockingPrompt`-coördinator in `AppRoot` met volgorde SelfStatus > Assignment > SelfSetup; verplaats `AssignmentDialog` uit `TasksTab`; verifieer het scenario "Meerdere meldingen bij het opstarten" op emulator (status verouderd + toewijzing boven limiet)
- [ ] 3.2 Vervang `RadioCheckDialog` door `PhoneCheckBanner` + `PhoneCheckScreen` (checklist, belangrijkste probleem bovenaan, polling blijft); verifieer met Bluetooth en locatie uit op emulator dat de balk verschijnt en binnen enkele seconden verdwijnt na aanzetten
- [ ] 3.3 Rode balk "Delen met anderen staat uit" met "Aanzetten" als de dienst niet draait; verifieer door de inzet te stoppen op het syncscherm en terug te gaan
- [ ] 3.4 Werk de peer-sync-tekst in `HelpScreen.kt` bij voor de statusbalk en checklist

## 4. Startscherm Nu (D3)

- [ ] 4.1 `Tab.NOW` als eerste en standaardtabblad; `Nav.back()` en `showOnMap`/`returnTo` aangepast zodat terug naar Nu gaat; verifieer op emulator dat de app opent op Nu en dat terug vanaf Kaart naar Nu gaat
- [ ] 4.2 `NowTab`: lokale weerswaarschuwingen, "Beoordelen (n)" voor coordinators, mijn lopende taken met "Klaar", eigen-statuskaart, lege toestand met knop naar Taken; badge verhuist van Taken naar Nu; verifieer de drie scenario's van "Startscherm Nu"
- [ ] 4.3 Helptekst: korte uitleg van het tabblad Nu

## 5. Taken (D5, D6, D7)

- [ ] 5.1 `BottomActionBar` (gedeeld) en gebruik op TaskDetail: "Ik doe dit" / "Klaar", "Ik stop hiermee" in het overflowmenu van de bovenbalk; verifieer op een 360dp-emulator dat "Klaar" zonder scrollen zichtbaar is
- [ ] 5.2 Coordinatoroverzicht: `TabRow` Beoordelen/Open/Bezig, chip "Alleen mijn taken", overflowmenu "Afgerond" en "Logboek" met badge, `ExtendedFloatingActionButton("Taak")`; verifieer de scenario's "Alle tabbladen in beeld" en "Logboek met nieuwe regels"
- [ ] 5.3 `Labels.priority` naar woorden zonder P-code, icoon per niveau in `TaskRow`, dropdowns en kaart; pas tests in `core` aan die de labels gebruiken; verifieer met `./gradlew test` en visueel in de takenlijst
- [ ] 5.4 Icoon naast het ernstbolletje in `PersonRow` en het adreskaartje; legendaknop op de kaart met bottom sheet; verifieer met de kleurenblind-simulatie (Ontwikkelaarsopties → Kleurruimte simuleren) dat ernst en prioriteit leesbaar blijven

## 6. Adresbezoek en persoon invoeren (D11, people)

- [ ] 6.1 Per bewoner chips "Aangetroffen"/"Niet thuis", "Bezoek afronden" in `BottomActionBar` met label "Afronden: niemand thuis" als niemand aangetroffen is, vastleggen via `emitPending` met melding "✓ Contact vastgelegd met n van m bewoners"; verifieer de scenario's uit `households`
- [ ] 6.2 PersonNew: hoofdknop "Opslaan" (opent adres/persoon) en tweede knop "+ Nog iemand invoeren" in `BottomActionBar`, melding "✓ n personen opgeslagen"; verifieer de scenario's uit `people` "Snelle invoer van mensen" en werk de helptekst bij ("Opslaan en volgende" → "+ Nog iemand invoeren")

## 7. Gemeenschap aanmaken als wizard (D10)

- [ ] 7.1 `CreateCommunity` als stapper (5 stappen, "Stap n van 5", "Volgende" onderaan, "Later" bij hoofdkwartier en weer, `Notice` bij ontbrekende invoer, systeem-terug één stap terug, keuzes bewaard in `rememberSaveable`); verifieer de drie scenario's van "Community aanmaken" op emulator, ook na draaien van het scherm

## 8. Woordenlijst (D12) — na goedkeuring van open vraag 3

- [ ] 8.1 Pas `Labels` (rol "Coordinator", taakstatussen) en alle UI-teksten in `app` aan volgens de woordenlijst; controleer met `grep -rniE '"[^"]*(community|beheerder|sync|peer|inzet)[^"]*"' app/src/main` dat er buiten het syncscherm geen treffers meer zijn
- [ ] 8.2 Notificatieteksten van `DeploymentService` en de helptekst volgens de woordenlijst; verifieer door de app en de meldingen door te lopen
- [ ] 8.3 Voeg de woordenlijst als sectie "Woorden in de UI" toe aan `CLAUDE.md`

## 9. Meer-tab en afronding

- [ ] 9.1 Volgorde Meer: Weer, Gegevens delen, Hulpverleners, Offline kaarten, Instellingen, Hulp en voorbereiding, App delen, Over; verifieer op emulator
- [ ] 9.2 Doorloop op een echt toestel met grote letters de flows: eerste start (wizard), adresbezoek, taak oppakken en afronden, persoon invoeren, met Bluetooth uit; noteer bevindingen hier
- [ ] 9.3 Bouw met `scripts/release.sh minor` en controleer `./gradlew checkNoProprietaryDeps`
