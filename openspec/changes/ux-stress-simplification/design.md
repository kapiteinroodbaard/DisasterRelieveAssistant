# Design

## Context

- Alle wijzigingen lopen via `Repository.emit`/`emitAll`: het event wordt direct in het eventlog gezet, de projectie wordt opnieuw berekend en `localChanges` start de sync. Er is nu geen terugkoppeling in de UI.
- Navigatie: `Nav` met `Tab` (MAP, TASKS, PEOPLE, MORE), startend op MAP; terug brengt eerst naar MAP.
- Blokkerende dialogen die onafhankelijk van elkaar verschijnen: `RadioCheckDialog` (AppRoot), `SelfStatusGate` (niet weg te klikken), `AssignmentDialog` (TasksTab), en de automatische navigatie naar `SelfSetup`.
- Labels staan in `core/domain/Labels` (`Role.ADMIN` → "Beheerder", prioriteit "P1 – Levensbedreigend", taakstatus "Verzoek").
- Hints gebruiken `Hint` (bodySmall, `onSurfaceVariant`). Statuskeuzes zijn `StatusDropdown` (design D1 van usability-feedback); daar verandert deze change niets aan.
- Er bestaat geen event om een contact (`PersonContact`), een verwijdering (`MarkerRemoved`, `OfferRemoved`, `NeedRemoved`) of een afmelding (`TaskLeft`) terug te draaien, behalve opnieuw aanmelden (`TaskJoined`).

## Goals / Non-Goals

**Goals:**
- Terugkoppeling en ongedaan maken zonder nieuwe eventtypes en zonder gevolgen voor het sync-protocol (MINOR-versie).
- Eén centrale plek voor meldingen, dialoogvolgorde en woorden, zodat nieuwe schermen het vanzelf goed doen.
- Geen eventtype, veld of enumwaarde hernoemen (`Role.ADMIN`, `TaskStatus.NEW` blijven).

**Non-Goals:**
- Knop "+ Melden" op de kaart (open vraag 1).
- Een andere bediening voor de statuskeuze (open vraag 2).
- Het aantal prioriteitsniveaus wijzigen (blijft 1–5 in het event).

## Decisions

### D1. Gedeelde meldingenhost
Eén `SnackbarHostState` in `AppRoot`, beschikbaar via een `CompositionLocal` (`LocalFeedback`), met `feedback.show(tekst, undo: (() -> Unit)?)`. Elk scherm roept die aan na een actie. Alleen de nieuwste melding is zichtbaar; een nieuwe vervangt de vorige (en legt de vorige definitief vast, zie D2). Duur: 6 s met "Ongedaan maken", 3 s zonder.
- *Alternatief*: Toast. Afgewezen: geen actieknop, slecht toegankelijk.

### D2. Ongedaan maken: uitgestelde vastlegging of terugzetten
Twee mechanismen, gekozen per actie:
- **Uitgesteld vastleggen** voor acties zonder tegen-event (contact, "Bezoek afronden", markering/hulpaanbod/behoefte verwijderen, afmelden): `Repository.emitPending(bodies): PendingId` maakt de ondertekende events aan en zet ze in een lijst `pending`; de projectie rekent over `events + pending`, zodat de UI het meteen toont, maar ze worden nog niet opgeslagen of gesynchroniseerd. Na het verlopen van de melding, bij een nieuwe melding of bij `onStop` van de activity volgt `commit` (opslaan + `localChanges`). "Ongedaan maken" haalt ze uit `pending` en projecteert opnieuw. Andere toestellen zien dus nooit iets terugdraaien.
- **Terugzetten** voor statuswijzigingen (gezondheid, verblijf, veiligheid, prioriteit, maximum hulpverleners): direct vastleggen zoals nu; "Ongedaan maken" legt een nieuw event met de vorige waarde vast. Zo ziet de rest van de gemeenschap de wijziging meteen; een gezondheidswijziging blijft wel als contact tellen (dat contact was echt).
- *Alternatief*: nieuwe `*Undone`-events. Afgewezen: nieuw eventtype per actie, oudere versies zouden de terugdraaiing negeren.
- Risico: proces wordt gedood binnen 6 s zonder `onStop` (crash) → de actie gaat verloren. Acceptabel; de gebruiker ziet dan dat het contact ontbreekt.

### D3. Tabblad "Nu"
Nieuw `Tab.NOW` als eerste en standaardtabblad; `Nav.back()` gaat naar NOW in plaats van MAP. `NowTab` toont, op volgorde: lokale weerswaarschuwingen (`WeatherParsers.local` op de opgeslagen feed), "Beoordelen (n)" voor coordinators, mijn lopende taken (`state.activeTasksOf(me)`) met "Klaar" (dialoog voor afsluitende opmerking blijft), mijn status (de inhoud van `SelfStatusGate` als kaart) en als er niets is "Je hebt geen taak" met een knop naar Taken. De badge met verzoeken verhuist van Taken naar Nu. Vijf tabbladen past binnen de Material-richtlijn (3–5).

### D4. Leesbaarheid
- `Theme`: eigen `Typography` met bodyMedium/bodyLarge ≥ 16sp, bodySmall 14sp; `onSurfaceVariant` donkerder zodat AA gehaald wordt in licht en donker.
- `Hint` blijft voor bijzaken; nieuw `Notice(icon, tekst, kleur)` (gekleurde kaart) voor informatie die nodig is om verder te kunnen (takenlimiet, adres op slot, verzoek wacht, taak vol).
- Lange teksten (onboarding, InitialSync, helpkaarten) inkorten tot ≤ 2 korte zinnen; de rest achter `Collapsible("Meer uitleg")`.
- Vaste maten die tekst afsnijden verwijderen (o.a. het veld "Anders" bij groep, 96×60dp).
- Prioriteitskleur P3 `#F9A825` vervangen door een donkerder geel/oker dat 4,5:1 haalt.

### D5. Vaste hoofdactie
Gedeelde `BottomActionBar(primary, secondary?)` als `bottomBar` van een `Scaffold` op TaskDetail, AddressDetail, PersonNew en de wizard. TaskDetail: "Ik doe dit" (niet aangemeld) of "Klaar" (aangemeld); "Ik stop hiermee" verhuist naar het overflowmenu in de bovenbalk. "Vragen hoe het gaat" (coordinator) blijft in de inhoud.

### D6. Coordinatoroverzicht
`TabRow` (geen scroll) met Beoordelen / Open / Bezig; een `FilterChip` "Alleen mijn taken" boven de lijst; een overflowmenu (met badge voor nieuwe logboekregels) met "Afgerond" en "Logboek". De FAB wordt `ExtendedFloatingActionButton("Taak")`.

### D7. Prioriteit en kleur
`Labels.priority` → "Levensbedreigend", "Hoog", "Gemiddeld", "Laag", "Zeer laag". In `TaskRow` vervangt een icoon plus kort woord het "P1"-label. Icoon per niveau: `PriorityHigh`/`KeyboardDoubleArrowUp`/`Remove`/`KeyboardArrowDown`/`KeyboardDoubleArrowDown`. Het ernstbolletje in `PersonRow` krijgt een icoon (✓, !, ?, ✝) naast de kleur. De kaart krijgt een kleine knop "Legenda" (ⓘ) die een bottom sheet opent met de huissymbolen, ernstkleuren, hulpverlenerstippen en taak-/HQ-icoon.

### D8. Eén blokkerende melding tegelijk
Een `BlockingPrompt`-coördinator in `AppRoot` kiest per compositie hoogstens één prompt: `SelfStatus` > `Assignment` > `SelfSetup`. `AssignmentDialog` verhuist uit `TasksTab` naar die coördinator, zodat hij ook op Nu en Kaart werkt. `RadioCheckDialog` wordt `PhoneCheckBanner` (rode/oranje balk onder de bovenbalk, ook op detailschermen) plus een scherm `PhoneCheckScreen` met de checklist; de polling elke 2 s blijft zolang er problemen zijn. "Inzet gestopt" wordt een rode balk met "Aanzetten" (`requestPermissions`), boven de telefoonbalk.

### D9. Aanraakdoelen
Filterknop kaart en naam-wijzigen-knop naar 48dp (`minimumInteractiveComponentSize`). Klik op het HQ opent een `ModalBottomSheet` met naam, adres, "Navigeren" in plaats van een Toast. Checken met de Accessibility Scanner op alle hoofdschermen.

### D10. Wizard gemeenschap aanmaken
`CreateCommunity` wordt een stapper met `step` in `rememberSaveable`; elke stap gebruikt de bestaande pickers (`CommunityLocationPicker`, `HeadquartersPicker`, `WarningRegionDialog`). "Volgende" is altijd bedienbaar; ontbreekt iets, dan verschijnt een `Notice` met wat er ontbreekt (in plaats van een uitgeschakelde knop). Systeem-terug gaat één stap terug. Stap 5 vat samen en heeft "Aanmaken".

### D11. Adresbezoek
`absent: Set` blijft intern, maar per bewoner tonen twee `FilterChip`'s "Aangetroffen" / "Niet thuis" (standaard aangetroffen). "Bezoek afronden" in de `BottomActionBar`, label wisselt naar "Afronden: niemand thuis" als niemand aangetroffen is (dan alleen sluiten). Het vastleggen gaat via D2 (uitgesteld), met melding "✓ Contact vastgelegd met n van m bewoners".

### D12. Woordenlijst
Labels en teksten volgen onderstaande lijst; de lijst komt ook in `CLAUDE.md` (sectie "Woorden in de UI") zodat nieuwe schermen hem volgen. Ter goedkeuring door de opdrachtgever (zie open vraag 3).

| Nu | Wordt | Waar |
|---|---|---|
| community | gemeenschap | overal |
| beheerder | coordinator | overal (event blijft `ADMIN`) |
| Inzet actief / Inzet gestopt / Starten / Stoppen | Delen met anderen aan / uit · Aanzetten / Uitzetten | bovenbalk, sync, melding dienst |
| Laatste sync 2 min geleden | Bijgewerkt 2 min geleden | bovenbalk |
| Synchroniseert met 2… | Wisselt gegevens uit met 2 telefoons… | bovenbalk |
| Zoekt naar andere toestellen… | Zoekt telefoons in de buurt… | bovenbalk, eerste sync |
| peers / toestellen | telefoons | sync, eerste sync |
| uitgaand / inkomend | (alleen onder "Details" op het syncscherm) | sync |
| Synchronisatie (menu) | Gegevens delen | Meer, titel syncscherm |
| Kaartpakketten | Offline kaarten | Meer, scherm |
| adresindex | adreslijst | zoekmeldingen |
| Verzoek / Verzoeken | Nog beoordelen / Beoordelen | taakstatus, tabblad |
| Open | Wacht op iemand | taakstatus voor hulpverleners (tab blijft "Open") |
| In uitvoering | Bezig | taakstatus |
| Afgerond | Klaar | taakstatus |
| Aanmelden / Afmelden | Ik doe dit / Ik stop hiermee | taakscherm |
| Afronden | Klaar | taakscherm |
| Statusupdate vragen | Vragen hoe het gaat | taakscherm |
| Update plaatsen | Bericht plaatsen | taakscherm |
| overboekt | te veel mensen | taakregel |
| takenlimiet | maximaal n taken tegelijk | meldingen, instellingen |
| Gemeenschapstaak | Taak | titel, FAB, kaart |
| Behoefte / Behoefte melden | Hulpvraag / Hulp vragen | persoon, adres |
| Hulpaanbod | Kan helpen met | persoon |
| Verblijf | Waar is … nu? | persoon, adres |
| Niet aangetroffen | Niet thuis | adres |
| Tijdlijn | Geschiedenis | persoon, adres |
| Markering plaatsen | Iets op de kaart zetten | kaart |
| Hulpverlener toelaten | Iemand toelaten | Hulpverleners |
| Intrekken | Toegang afnemen | Hulpverleners |
| Ontkoppelen / Ik ben dit niet (ontkoppelen) | Dit is iemand anders / Dit ben ik niet | persoon, hulpverlener |

## Risks / Trade-offs

- [Pending-events en sync] Een uitgesteld event heeft een HLC van het moment van aanmaken; vastleggen 6 s later is geen probleem voor de volgorde-onafhankelijke projector. → Geen maatregel nodig; test met `ProjectorTest` dat `events + pending` gelijk projecteert.
- [Vijf tabbladen] Labels kunnen op smalle telefoons krap worden. → Korte labels (Nu, Kaart, Taken, Mensen, Meer) en testen op 360dp met grootste letters.
- [Woordwijzigingen] Bestaande gebruikers kennen de oude woorden. → De app is nog niet in gebruik; helptekst gelijk bijwerken.
- [Tekstgrootte] Grotere tekst maakt lijsten langer. → Ondergeschikte regels inkorten in plaats van kleiner maken.

## Open Questions

1. **"+ Melden" op de kaart** (UX-punt 2): op verzoek voorlopig geparkeerd; acties blijven achter lang indrukken. Daardoor heeft "Nu" (D3) voorlopig geen kaart "Iets melden".
2. **Statuskeuze** (UX-punt 5): de dropdown blijft. Alternatieven ter keuze, die allemaal minder kleur gebruiken dan het oude knoppenraster:
   - a. *Bottom sheet in plaats van dropdownmenu*: hetzelfde rustige veld, maar een tik opent een paneel van onderen met grote rijen (icoon + woord, 56dp). Nog steeds 2 tikken, maar beter leesbaar en beter te raken dan het kleine menu. Kleur alleen als stip.
   - b. *Snelknop voor de meest voorkomende uitkomst*: per bewoner op het adresbezoek één knop "✓ Alles in orde" (gezond + thuis + aangetroffen); alleen bij afwijkingen gebruik je de dropdowns. Eén tik voor het grootste deel van de bezoeken.
   - c. *Neutrale chips*: alle opties zichtbaar als grijze chips, alleen de gekozen optie krijgt kleur. Eén tik, maar meer ruimte.
   Advies: a + b samen.
3. **Woordenlijst** (D12): goedkeuren of aanpassen vóór de implementatie van taak 8.
