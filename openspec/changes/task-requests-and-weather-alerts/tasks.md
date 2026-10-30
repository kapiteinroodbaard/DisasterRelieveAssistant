# Tasks

## 1. Weerswaarschuwingen per regio (core)

- [x] 1.1 Bron en licentie van de regiolijst kiezen (design D1, bij voorkeur MeteoAlarm-geocodes) en vastleggen in design.md; script in `scripts/` dat `app/src/main/assets/weather/regions.json` genereert met alle MeteoAlarm-landen (feednaam, Nederlandse naam) en per regio EMMA_ID en naam; verifieer de grootte (< 150 KB) en dat elke regio uit de huidige feeds in de lijst staat — MeteoAlarm-geocodes 2026-07-31 (CC BY 4.0), `scripts/gen_meteo_regions.py`, 57 KB, 38 landen/2006 regio's; alle EMMA_ID's uit 38 actuele feeds aanwezig behalve HR018, HR019, HR023 (koppeling op naam)
- [x] 1.2 `MeteoRegions` in `core`: lijst laden, landen, regio's per land, regio op code opzoeken; verifieer met tests (NL bevat Utrecht, BE bevat Limburg met EMMA-code, Noorwegen zonder regio's) — `MeteoRegions` en `WarningArea` met tests in `WeatherParsersTest`
- [x] 1.3 Parser: `emmaId` uit de link afleiden (nieuw optioneel veld met default), opkomende waarschuwingen expliciet doorlaten; `relevant` matcht op polygoon, `areaCode`/`emmaId` en daarna genormaliseerde naam, met "regio onbekend" als aparte uitkomst; verifieer met `WeatherParsersTest` op een opgeslagen feed (BE: NUTS2-code, EMMA_ID uit link, naammatch, onset in de toekomst blijft, verlopen valt weg) — getest met opgeslagen BE- en NL-feed; een live test achter `DRA_NET_TEST` is niet toegevoegd, de live feed is wel op de emulator gecontroleerd (2.2)

## 2. Weerscherm en melding (app)

- [x] 2.1 Land- en regiokeuze uit de meegeleverde lijst (eerst land, dan regio met zoekveld) die `CommunitySettings` uitgeeft; stap "Weerswaarschuwingen: land en regio" bij het aanmaken van de gemeenschap (overslaan mag, land vooringevuld uit de plaatsnaam van Nominatim); herinneringskaart op het weerscherm voor beheerders zolang er geen regio is; optie "Land buiten MeteoAlarm (Europa)" (design D1) met melding dat er geen waarschuwingen beschikbaar zijn — geverifieerd op de emulator: herinnering zonder land, keuze Nederland → Utrecht met lege feed, "Land buiten MeteoAlarm" toont de melding zonder herinnering. Nog niet op de emulator gezien: de stap bij het aanmaken van een nieuwe gemeenschap en dat een hulpverlener geen keuzeknop ziet (volgt uit de isAdmin-controle)
- [x] 2.2 `WeatherFetcher`: `DEFAULT_COUNTRY` weg, feed van het gekozen land (geen land → geen feed), `knmi_seamless` alleen voor Nederland en anders `best_match`; weerscherm toont "Waarschuwingsregio: X (land)", zonder regio "Nog geen waarschuwingsregio gekozen" met alle landelijke waarschuwingen, en opkomende waarschuwingen met "vanaf" — geverifieerd op de emulator tegen de live Duitse feed (cleartext naar een lokale testserver is geblokkeerd): regio Kreis Lörrach toont "Code geel: gale-force gusts · Vanaf …", de rest onder "Elders in het land", bron "Open-Meteo" (best_match)
- [x] 2.3 Notificatie bij een nieuwe of zwaardere relevante waarschuwing (design D4): kanaal `weather_warnings`, sleutels (gebied, soort, niveau + vervaltijd) bewaard in eigen SharedPreferences, tik opent weerscherm — geverifieerd op de emulator: melding bij eerste ophalen, tik opent het weerscherm, geen nieuwe melding bij opnieuw ophalen en na herstart van de app. Opschaling naar een hoger niveau en ontvangst via synchronisatie zijn niet live te testen; volgt uit de sleutel met niveau en het observeren van de projectie (6.1)
- [x] 2.4 Bronvermelding van de regiolijst in "Over"; `./gradlew checkNoProprietaryDeps` — OK

## 3. Takenmodel (core)

- [x] 3.1 "Status opnemen" ontstaat met P2 en maximaal 1 hulpverlener (design D5); heropende taak houdt prioriteit; verifieer met tests (nieuwe taak is OPEN met 0/1, triage overschrijft, heropenen behoudt) — `PeopleTest`
- [x] 3.2 `openSince` op `Task` (laatste overgang naar open: triage of laatste afmelding, bij status opnemen het ontstaan); verifieer met een test (triage, aanmelden, afmelden zet de tijd opnieuw) — `TaskCoordinationTest`
- [x] 3.3 Event `TaskLimitSet(limit)` met type `task_limit_set`; projector alleen voor beheerders, begrensd 1–10, logboekregel; `taskLimit` in de projectie (default 2), `WIP_LIMIT` vervangen door de instelling, ook bij toewijzing boven de limiet; verifieer met tests (beheerder zet 3, niet-beheerder genegeerd, 0 en 11 begrensd, encode/decode, toewijzing boven limiet 3) — `TaskCoordinationTest`
- [x] 3.4 Labels: `TaskStatus.NEW` → "Verzoek"; "WIP" nergens meer in UI-teksten; verifieer met `grep -rni "wip" app/src/main core/src/main` (alleen code-identifiers) en de bestaande labeltests — grep vindt geen "WIP" meer

## 4. Taakschermen (app)

- [x] 4.1 Coordinatortabs Verzoeken · Open · Bezig · Mijn · Klaar · Logboek (design D6) met uitlegkaart, wachttijd, "open sinds" in waarschuwingskleur na een uur en namen bij Bezig; badge met het aantal verzoeken op het tabblad Taken — geverifieerd op de emulator met een behoefte (verzoek, badge "1"), een geprioriteerde taak (open) en een toegewezen taak (bezig). De rode markering na een uur is niet live gezien
- [x] 4.2 Taakscherm: verzoekkaart en dropdowns Status, Prioriteit, Hulpverleners en Toewijzen voor beheerders, alleen-lezen voor hulpverleners (design D7); `TriageDialog` en de knoppen Prioriteren/Toewijzen verwijderen — geverifieerd op de emulator: verzoek → "Open (P3 – Gemiddeld)", Hulpverleners uit bij een verzoek, toewijzen via dropdown, "Afgerond" opent de opmerkingsdialoog. De alleen-lezenweergave voor hulpverleners is niet op een tweede toestel gezien
- [x] 4.3 Gemeenschapstaak aanmaken met dropdowns Prioriteit (P3) en Hulpverleners (2) en knop "Aanmaken" — geverifieerd op de emulator via de knop in het takenscherm (P2, 4 hulpverleners); het lang-tikmenu op de kaart gebruikt hetzelfde scherm
- [x] 4.4 Instelling "Takenlimiet" in Instellingen (alleen beheerders) die `TaskLimitSet` uitgeeft; takenlijst, taakscherm en toewijzen tonen de ingestelde limiet — geverifieerd op de emulator: limiet 3 gekozen, toewijzen toont "(0/3 taken)"

## 5. Specs en documentatie

- [ ] 5.1 Archiveer eerst `import-contacts` en `usability-feedback`; werk na afronden CLAUDE.md bij (takenlimiet, land en regio voor weerswaarschuwingen) — CLAUDE.md is bijgewerkt; archiveren wacht op de integratietests van die changes

## 6. Integratie

- [ ] 6.1 Bouw met `scripts/release.sh minor` en controleer op twee echte toestellen: een "status opnemen"-taak is zonder coordinator op te pakken, een gewijzigde takenlimiet en een toewijzing via dropdown komen na synchronisatie aan, en een weerswaarschuwing die het ene toestel ophaalt geeft op het andere na synchronisatie een melding
