# Design

## Context

Zie proposal.md (Why) en de spec-delta's voor het gedrag. Relevante bestaande stukken:

- **Weer**: `WeatherFetcher.fetch` haalt Open-Meteo en de MeteoAlarm legacy Atom-feed
  (`feeds.meteoalarm.org/feeds/meteoalarm-legacy-atom-<land>`) op en geeft een `WeatherFetched`-event uit met alle
  waarschuwingen van het land. `WeatherParsers.relevant` filtert op polygoon of op `CommunitySettings.meteoAlarmRegion`.
  Controle op 2026-10-30: de feeds van Nederland, België, Duitsland en Frankrijk bevatten **geen** `cap:polygon`; een
  entry heeft één `cap:geocode` (bijv. `NUTS2` = `BE22`) en een link met `geocode=EMMA_ID:BE007`. Zonder gekozen regio
  is `relevant` dus altijd leeg, en het weerscherm toont dan "Geen waarschuwingen voor dit gebied." met de provincie
  onder "Elders in het land". `WeatherFetcher.regions` bouwt de keuzelijst uit de waarschuwingen van nú; de Nederlandse
  feed was bij controle leeg, dus dan valt er niets te kiezen. Dit is de oorzaak van de gemiste waarschuwing.
  Het land is bovendien niet te kiezen: `CommunitySettings.meteoAlarmCountry` bestaat, maar de app stuurt altijd
  `WeatherFetcher.DEFAULT_COUNTRY = "netherlands"` mee. De verwachting gebruikt `models=knmi_seamless`, dat voor
  Nederland bedoeld is.
- **Taken**: `Task.status` is afgeleid (NEW zonder prioriteit, OPEN zonder hulpverleners, IN_PROGRESS, DONE). De
  projector maakt "status opnemen" aan zonder prioriteit (`Projector`, `TaskKind.STATUS_CHECK`). `WIP_LIMIT = 2` is een
  constante in `CommunityState.kt`, gebruikt in projector (toewijzing boven de limiet) en `TasksScreen`.
  Coordinatortabs: Nieuw, Lopend (OPEN + IN_PROGRESS), Mijn, Klaar, Logboek. Wijzigen gaat via knoppen
  "Prioriteren" (`TriageDialog`), "Toewijzen" (lijstdialoog) en "Afronden".
- **Notificaties**: `DeploymentService.notifyUser(key, …, seen)` op kanaal `CHANNEL_ALERTS`, met een set al gemelde
  sleutels, gebruikt voor statusverzoeken en toewijzingen.

## Goals / Non-Goals

**Goals:**
- De app werkt in elk land dat MeteoAlarm dekt, niet alleen in Nederland.
- Een waarschuwing voor de regio van de gemeenschap wordt getoond en gemeld nadat de coordinator eenmalig land en
  regio koos; die keuze is altijd mogelijk, ook zonder internet en zonder actuele waarschuwingen.
- Standaardtaken lopen door zonder tussenkomst van de coordinator; de coordinator ziet wat op hem wacht en wat blijft
  liggen.
- Geen eventtype of veld hernoemd of verwijderd (MINOR-versie).

**Non-Goals:**
- Andere waarschuwingsbronnen dan MeteoAlarm (bijv. KNMI- of NL-Alert-feeds direct).
- Een afgeronde taak heropenen of een taak terugzetten naar verzoek (er is geen event voor; status-dropdown biedt
  alleen bestaande overgangen).
- Standaardprioriteit voor behoeftetaken en gemeenschapstaken: die blijven verzoek tot de coordinator beslist.

## Decisions

### D1. Land en regio eenmalig gekozen door de coordinator, uit een meegeleverde lijst
Geen automatische bepaling uit de locatie: dat vraagt grenzen voor elk land en werkt dan nog niet overal. In plaats
daarvan kiest een beheerder één keer land en regio voor de hele gemeenschap; de keuze reist mee in het bestaande
`community_settings`-event (`meteoAlarmCountry`, `meteoAlarmRegion`, `meteoAlarmRegionName`), dus geen nieuw event.
- Een asset `weather/regions.json` (57 KB) bevat per MeteoAlarm-land (38) de ISO-code, de feednaam (bijv.
  `belgium`), de Nederlandse naam en de regio's als `EMMA_ID` + naam, zonder grenzen. Bron: de officiële
  MeteoAlarm-geocodes (`gitlab.com/meteoalarm-pm-group/documents`, `MeteoAlarm_Geocodes_2026_07_31.json`, 2006
  regio's in 30 landen), CC BY 4.0 zoals de feeds; `scripts/gen_meteo_regions.py` genereert de asset. Controle op
  2026-10-30: alle `EMMA_ID`'s in de actuele feeds staan erin, op drie Kroatische na (koppeling dan op naam).
  `MeteoRegions` in `core` (pure Kotlin, met test) leest de lijst.
- Landen zonder regio's in de lijst (o.a. Noorwegen, Zwitserland, Israël, Zweden, Verenigd Koninkrijk) sturen in de
  feed een `cap:polygon` per waarschuwing. Daar koppelt de app op de locatie van de gemeenschap; de beheerder kiest
  alleen het land, de regiokeuze toont "Op de locatie van de gemeenschap" en er komt geen herinnering.
- De keuzelijst "Regio kiezen" komt uit deze lijst, niet meer uit de actuele feed: eerst land, dan regio (met zoekveld
  bij lange lijsten). Werkt dus offline en in een rustige periode.
- Bij het aanmaken van de gemeenschap volgt na de locatie een stap "Weerswaarschuwingen: land en regio" (overslaan
  mag). Kwam de locatie uit de zoekfunctie (Nominatim), dan wordt het land vooringevuld uit de landcode van het
  zoekresultaat; de regio kiest de beheerder zelf.
- Zolang er geen regio is, toont het weerscherm beheerders een herinneringskaart met knop. `DEFAULT_COUNTRY` vervalt:
  zonder gekozen land wordt geen waarschuwingsfeed opgehaald en zegt het weerscherm dat er nog geen land gekozen is.
  Dat geldt ook voor bestaande gemeenschappen: die koppelden zonder regio toch al geen waarschuwing aan het gebied,
  en de herinnering vraagt de beheerder om te kiezen. Een eerder gekozen regio (met land) blijft gelden.
- Land buiten MeteoAlarm: de landkeuze heeft als laatste optie "Land buiten MeteoAlarm (Europa)", opgeslagen als
  `meteoAlarmCountry = "none"` (`MeteoRegions.NO_COVERAGE`) zonder regio. Dan wordt geen feed opgehaald, toont het
  weerscherm dat er voor het gebied geen waarschuwingen beschikbaar zijn en verschijnt geen herinnering. Oudere
  versies proberen de feed `…-none` op te halen, die faalt; zij tonen "Waarschuwingen konden niet worden opgehaald".
- Verwachting: `models=knmi_seamless` alleen als het land Nederland is, anders `best_match`, zodat de verwachting
  overal de beste lokale modellen gebruikt.
- *Alternatief*: regio automatisch bepalen met meegeleverde grenzen. Afgewezen: grote asset per land, bron en
  licentie per land, en randgevallen langs grenzen; een eenmalige keuze door de coordinator is eenvoudiger en werkt
  in elk land.
- *Alternatief*: reverse geocoding via Nominatim. Afgewezen: Nominatim gebruiken we alleen op verzoek van de
  gebruiker (design D10 van de eerste change), en de regiocodes van MeteoAlarm staan er niet in.

### D2. Waarschuwing koppelen op code én naam
Bestaande velden van `WeatherWarning` blijven; de parser vult `areaCode` met de geocode-waarde en leidt het
`EMMA_ID` uit de link af in één nieuw, optioneel veld `emmaId` (default `""`; oudere versies slaan het over dankzij
`ignoreUnknownKeys`). `relevant` matcht polygoon (als die er ooit is), dan `areaCode` of `emmaId` tegen de codes van
de gekozen regio, en als laatste de genormaliseerde `areaName` tegen de regionaam. Zonder gekozen regio geeft een
nieuwe functie `scope()` "geen regio", zodat het weerscherm "Nog geen waarschuwingsregio gekozen" toont met alle
waarschuwingen van het land als "mogelijk van toepassing"; er volgt dan geen notificatie (D4).

### D3. Opkomende waarschuwingen
De parser laat waarschuwingen met een `onset` in de toekomst al door (alleen verlopen worden weggelaten); dit wordt
expliciet getest. De kaart toont "vanaf <dag tijd>" als `onset` in de toekomst ligt en "tot <dag tijd>" als hij
geldt. Waarschuwingen van ernst `Minor` (groen) tellen niet als waarschuwing voor de melding.

### D4. Notificatie bij een nieuwe waarschuwing
`DeploymentService` observeert `state.weather` en de waarschuwingsregio (dus ook binnengekomen via sync) en
berekent de lokale waarschuwingen. Voor elke waarschuwing met ernst ≥ Moderate die nog niet verlopen is volgt één
notificatie op kanaal `weather_warnings` (hoge prioriteit), met titel "Weerswaarschuwing: Code oranje" en tekst
soort, gebied en periode; tikken opent het weerscherm (extra `screen=weather` naar `MainActivity`). De sleutel is
gebied + soort + niveau, bewaard met de vervaltijd in eigen SharedPreferences (`weather_alerts`, maximaal 200); zo
geven een nieuwe CAP-identifier bij een update, opnieuw ophalen of een herstart geen dubbele melding, en mag een
nieuwe waarschuwing van dezelfde soort na het verlopen van de vorige wel opnieuw melden. Een hoger niveau geeft een
nieuwe sleutel en dus een nieuwe melding. Zonder gekozen regio (of buiten MeteoAlarm) volgt geen melding. De melding
loopt via de inzet-dienst, dus alleen op toestellen waar de inzet actief is; dat is ook de enige manier waarop
weerdata via synchronisatie binnenkomt.

### D5. Standaardprioriteit voor "status opnemen"
De projector maakt een `STATUS_CHECK`-taak aan met `priority = 2` en `maxHelpers = 1` (constanten
`STATUS_CHECK_PRIORITY`, `STATUS_CHECK_MAX_HELPERS`). Een latere `task_triaged` overschrijft dat zoals gewoonlijk; de
logboekregel "gaf prioriteit" voor de eerste triage verschijnt dan als "wijzigde prioriteit". Een heropende taak
(nieuwe bewoner) houdt de prioriteit die hij had. Omdat taken bij elke projectie opnieuw worden opgebouwd, krijgen ook
bestaande status-opnemen-taken zonder triage deze standaard.

### D6. Verzoeken en coordinatortabs
Alleen labels en indeling; `TaskStatus.NEW` blijft intern. `Labels.taskStatus(NEW)` = "Verzoek". Coordinatortabs:
**Verzoeken** (n) · **Open** (n) · **Bezig** (n) · Mijn · Klaar · Logboek.
- Verzoeken: bovenaan een uitlegkaart "Verzoeken zijn nog niet zichtbaar voor hulpverleners. Kies een prioriteit,
  dan kunnen ze worden opgepakt." en per regel hoe lang het verzoek al wacht. Is er minstens één verzoek, dan toont de
  tab een badge.
- Open: geprioriteerd, nog niemand aangemeld; gesorteerd op prioriteit en dan langst wachtend, met "open sinds
  <duur>". Staat een taak langer dan 1 uur open, dan wordt de duur in de waarschuwingskleur getoond ("blijft liggen").
  "Open sinds" = tijdstip van de laatste overgang naar open (triage, of laatste afmelding); de projector houdt dat bij
  als `openSince` op `Task`.
- Bezig: minstens één aangemelde hulpverlener, met namen en bezetting.
- In het taakscherm staat bij een verzoek een opvallende kaart "Verzoek – wacht op prioriteit van de coordinator".

### D7. Dropdowns voor taakeigenschappen
In het taakscherm worden de regels Status, Prioriteit, Hulpverleners en Toegewezen voor beheerders vier
`StatusDropdown`s (uit `usability-feedback`); voor hulpverleners blijven het alleen-lezen regels.
- Prioriteit: P1–P5 met prioriteitskleur → `TaskTriaged(p, maxHelpers)`.
- Hulpverleners (maximum): 1–10 → `TaskTriaged(priority, n)`; uitgeschakeld zolang de taak een verzoek is (hint: kies
  eerst een prioriteit), omdat `task_triaged` altijd een prioriteit draagt.
- Toewijzen: actieve leden die nog niet aangemeld zijn, met hun belasting "(1/2 taken)" → `TaskAssigned`. De
  aangemelde namen staan onder het veld.
- Status: toont de huidige status; opties zijn alleen de bestaande overgangen: "Afgerond" (opent de bestaande dialoog
  voor de afsluitende opmerking). Bij een verzoek staat er ook "Open (P3 – Gemiddeld)", dat meteen prioriteit P3
  geeft; de coordinator past die daarna eventueel aan met de dropdown Prioriteit.
- Aanmelden, Afmelden, Afronden (voor de hulpverlener zelf) en Statusupdate vragen blijven knoppen: het zijn acties
  van de gebruiker, geen eigenschappen. `TriageDialog` verdwijnt; het formulier voor een gemeenschapstaak krijgt de
  dropdowns Prioriteit (standaard P3) en Hulpverleners (standaard 2) en een knop "Aanmaken".

### D8. Takenlimiet als gemeenschapsinstelling
Nieuw event `TaskLimitSet(limit: Int)` (`task_limit_set`); de projector past het toe als de auteur beheerder is,
begrensd op 1–10, laatste geldige wint (HLC), met logboekregel "zette de takenlimiet op 3" (categorie gemeenschap).
`CommunitySettings` krijgt `taskLimit` in de projectie (default 2 = `DEFAULT_TASK_LIMIT`); de constante `WIP_LIMIT`
verdwijnt en alle gebruik leest `state.settings.taskLimit`. Instellen: in Instellingen, sectie Gemeenschap (alleen
beheerders), dropdown "Takenlimiet – maximaal aantal taken tegelijk per hulpverlener".
- *Alternatief*: veld toevoegen aan `community_settings`. Afgewezen: oudere toestellen die daarna de weerregio
  instellen sturen het veld niet mee en zouden de limiet terugzetten.
- Verlaagt de beheerder de limiet onder het aantal taken dat iemand al heeft, dan blijft iedereen aangemeld; de
  hulpverlener kan alleen geen nieuwe taak oppakken tot hij onder de limiet zit.

## Risks / Trade-offs

- [De coordinator kiest nooit een regio] → stap bij het aanmaken en een herinneringskaart op het weerscherm; zonder
  regio toont de app wel alle landelijke waarschuwingen, maar meldt hij ze niet.
- [Meegeleverde regiolijst raakt verouderd als MeteoAlarm regio's wijzigt] → koppeling valt terug op naam; de lijst
  wordt met een script opnieuw gegenereerd bij een release.
- [MeteoAlarm wijzigt codes of de feed] → koppeling valt terug op naam; test met een opgeslagen feed en een live test
  achter `DRA_NET_TEST`.
- [Standaard P2 maakt "status opnemen" belangrijker dan sommige gemeenschapstaken] → bewust: contact met bewoners is
  na een ramp het eerste werk; de coordinator kan elke taak herprioriteren.
- [Oudere toestellen tonen status opnemen nog als nieuw en houden limiet 2] → acceptabel tot iedereen bijgewerkt is.

## Migration Plan

Geen datamigratie. MINOR-versie. Archiveer `import-contacts` en `usability-feedback` vóór deze change.

## Open Questions

- Bron en licentie van de regiolijst (D1); wordt beslist in taak 1.1.
