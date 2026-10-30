# Proposal

## Why

Uit gebruik blijkt dat taken blijven liggen en dat een weerswaarschuwing gemist werd:

- Er gold een weerswaarschuwing voor de provincie van de gebruiker, maar de app meldde "Geen waarschuwingen voor dit
  gebied". De MeteoAlarm-feed bevat geen gebiedspolygonen, dus de app kan een waarschuwing alleen aan de community
  koppelen via een waarschuwingsregio die een beheerder handmatig kiest. Die keuzelijst bevat bovendien alleen regio's
  met een waarschuwing die op dat moment geldt; in een rustige periode is hij leeg. Zonder gekozen regio valt elke
  waarschuwing onder "Elders in het land" en voelt het alsof de app alleen landelijk kijkt.
- Het land ligt vast op Nederland: gemeenschappen in andere landen krijgen geen waarschuwingen, terwijl de app ook
  daar bruikbaar moet zijn.
- Er komt geen melding als er een waarschuwing bijkomt; je moet zelf het weerscherm openen.
- Nieuwe taken staan op "nieuw" tot de coordinator ze een prioriteit geeft. Gebeurt dat niet snel, dan blijven ook de
  standaardtaken "status opnemen" (bij de bewoners langsgaan of contact opnemen) liggen.
- Voor de coordinator is niet duidelijk dat "nieuwe" taken op zijn beslissing wachten, en zijn overzicht "Lopend"
  maakt geen onderscheid tussen taken waaraan al gewerkt wordt en taken die niemand oppakt.
- Prioriteit, aantal hulpverleners, status en toewijzing wijzigen gaat via losse knoppen en dialogen.
- De WIP-limiet staat vast op 2 en heeft een Engelse vakterm als naam.

## What Changes

- **Waarschuwingsregio eenmalig gekozen, voor elk land**: een beheerder kiest bij het aanmaken van de gemeenschap (of
  later op het weerscherm) één keer land en regio voor de hele gemeenschap, voor elk land dat MeteoAlarm dekt. De
  keuzelijst zit offline in de app en bevat altijd alle regio's van het land, ook als er nergens een waarschuwing
  geldt. Zolang er geen regio is, krijgt de beheerder een herinnering. Waarschuwingen worden gekoppeld op regiocode
  en op naam. Opkomende waarschuwingen tellen mee en tonen "vanaf". Zonder regio zegt de app dat in plaats van "geen
  waarschuwingen", en toont hij de landelijke waarschuwingen. De weersverwachting gebruikt buiten Nederland het beste
  lokale model in plaats van KNMI.
- **Melding bij een weerswaarschuwing**: elk toestel geeft een notificatie zodra een nieuwe (of zwaardere) waarschuwing
  voor de regio van de gemeenschap binnenkomt, via eigen ophalen of via synchronisatie.
- **Taakeigenschappen als dropdown**: status, prioriteit, aantal hulpverleners en toewijzen worden in het taakscherm
  (en bij het aanmaken van een gemeenschapstaak) met een dropdown gekozen in plaats van knoppen en dialogen.
- **"Status opnemen" direct oppakbaar**: deze taken krijgen bij ontstaan standaard prioriteit P2 – Hoog en maximaal
  1 hulpverlener, zodat hulpverleners ze meteen kunnen oppakken. De coordinator kan dat nog wijzigen.
- **Verzoeken**: de status "nieuw" heet "verzoek". Het coordinatoroverzicht maakt duidelijk dat een verzoek nog niet
  zichtbaar is voor hulpverleners en op een prioriteit wacht.
- **Open en bezig apart**: de coordinator ziet taken die niemand oppakt ("Open") los van taken waaraan gewerkt wordt
  ("Bezig"), met hoe lang een taak al open staat, zodat hij ziet wat blijft liggen.
- **Takenlimiet instelbaar**: de WIP-limiet heet voortaan "takenlimiet" (maximaal aantal taken tegelijk per
  hulpverlener) en is een gemeenschapsinstelling die een beheerder kiest; standaard 2.

## Capabilities

### New Capabilities
<!-- geen -->

### Modified Capabilities
- `weather-info`: land en waarschuwingsregio eenmalig gekozen door een beheerder, voor elk MeteoAlarm-land en altijd
  volledig kiesbaar; opkomende waarschuwingen, duidelijke melding zonder regio, notificatie bij een nieuwe
  waarschuwing.
- `task-coordination`: verzoeken in plaats van nieuw, open en bezig gescheiden, dropdowns voor taakeigenschappen,
  standaardprioriteit voor "status opnemen", WIP-limiet wordt instelbare takenlimiet.

## Impact

- **Volgorde**: `task-coordination` ("Soorten taken", "Logboek voor de coordinator") wordt ook gewijzigd door de nog
  open change `usability-feedback`. De delta's hier bouwen op die versie voort; archiveer `import-contacts` en
  `usability-feedback` eerst. De dropdowns hergebruiken `StatusDropdown` uit `usability-feedback`.
- **Eventformaat**: nieuw event `task_limit_set` (beheerder); `TaskStatus.NEW`, `task_triaged` en
  `community_settings` blijven ongewijzigd. De standaardprioriteit van "status opnemen" is een projectieregel, geen
  event. Compatibel met 2.x, dus MINOR-versie. Oudere toestellen tonen "status opnemen" nog als nieuw, houden
  takenlimiet 2 en geven geen weermelding.
- **Code**: `core` (projector: standaardprioriteit, takenlimiet; regiolijst, koppeling van waarschuwingen,
  labels), `app` (taakscherm en gemeenschapstaak met dropdowns, coordinatortabs, instelling takenlimiet, weerscherm,
  notificatie in `DeploymentService`), stap bij het aanmaken van de gemeenschap,
  asset met alle MeteoAlarm-landen en -regio's (zonder grenzen).
