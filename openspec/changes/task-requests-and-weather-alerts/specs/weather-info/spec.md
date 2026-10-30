# Spec Delta

## MODIFIED Requirements

### Requirement: Weerswaarschuwingen
Geldende en opkomende weerswaarschuwingen voor de waarschuwingsregio van de gemeenschap SHALL zichtbaar worden getoond met niveau, soort en geldigheidsperiode, met bronvermelding. Een opkomende waarschuwing (begin in de toekomst) SHALL getoond worden met het tijdstip waarop hij ingaat. Waarschuwingen voor andere regio's van het land SHALL apart en minder opvallend getoond worden. Is er nog geen waarschuwingsregio gekozen, dan SHALL de app dat zeggen en alle waarschuwingen van het gekozen land als mogelijk van toepassing tonen, en SHALL hij niet melden dat er geen waarschuwingen zijn.

#### Scenario: Oranje waarschuwing voor wind
- **WHEN** een opgehaalde waarschuwing code oranje voor wind voor de regio van de gemeenschap bevat
- **THEN** toont de app deze waarschuwing opvallend met geldigheidsperiode

#### Scenario: Waarschuwing voor de eigen provincie
- **WHEN** de coordinator als regio de provincie Utrecht koos en de feed code geel voor gladheid bevat voor Utrecht
- **THEN** staat die waarschuwing bij de waarschuwingen voor het gebied en niet onder "Elders in het land"

#### Scenario: Opkomende waarschuwing
- **WHEN** een waarschuwing voor de regio morgen om 06:00 ingaat
- **THEN** toont de app hem nu al, met "vanaf" en het tijdstip waarop hij ingaat

#### Scenario: Nog geen regio gekozen
- **WHEN** de coordinator nog geen regio koos en de feed waarschuwingen voor het land bevat
- **THEN** toont de app "Nog geen waarschuwingsregio gekozen" met alle waarschuwingen van het land, en niet "Geen waarschuwingen voor dit gebied"

## ADDED Requirements

### Requirement: Waarschuwingsregio
Een beheerder SHALL eenmalig voor de hele gemeenschap een land en een waarschuwingsregio (bijv. provincie of district) kiezen, voor elk land dat MeteoAlarm dekt. De keuzelijst SHALL alle regio's van het land bevatten, ook als er op dat moment nergens een waarschuwing geldt, en SHALL zonder internet beschikbaar zijn. De keuze SHALL via synchronisatie voor alle leden gelden en later door een beheerder gewijzigd kunnen worden. Zolang er geen regio gekozen is, SHALL de app een beheerder daar bij het aanmaken van de gemeenschap en op het weerscherm om vragen. Het weerscherm SHALL tonen welk land en welke regio gebruikt worden. Een beheerder SHALL ook kunnen aangeven dat de gemeenschap in een land buiten MeteoAlarm ligt; de app SHALL dan melden dat er voor dat gebied geen weerswaarschuwingen beschikbaar zijn, geen herinnering meer tonen en de weersverwachting gewoon tonen.

#### Scenario: Regio kiezen bij aanmaken
- **WHEN** een beheerder een gemeenschap aanmaakt
- **THEN** kiest hij een land en een regio voor weerswaarschuwingen, of slaat dat over voor later

#### Scenario: Gemeenschap buiten Nederland
- **WHEN** een beheerder in België land België en regio Antwerpen kiest
- **THEN** halen alle toestellen de Belgische waarschuwingen op en tonen ze die voor Antwerpen bij het gebied

#### Scenario: Regio kiezen in een rustige periode
- **WHEN** er in het hele land geen waarschuwing geldt en een beheerder op "Regio kiezen" tikt
- **THEN** ziet hij toch alle regio's van het land om uit te kiezen

#### Scenario: Land buiten MeteoAlarm
- **WHEN** een beheerder van een gemeenschap in Kenia bij het land "Land buiten MeteoAlarm (Europa)" kiest
- **THEN** toont het weerscherm op alle toestellen de weersverwachting en "Voor dit gebied zijn geen weerswaarschuwingen beschikbaar; MeteoAlarm dekt alleen Europa", zonder herinnering om een regio te kiezen

#### Scenario: Herinnering voor de beheerder
- **WHEN** er nog geen regio gekozen is en een beheerder het weerscherm opent
- **THEN** ziet hij bovenaan een kaart "Kies de waarschuwingsregio van de gemeenschap" met een knop om te kiezen

### Requirement: Melding bij een weerswaarschuwing
Elk toestel SHALL een notificatie geven zodra er een nieuwe geldende of opkomende waarschuwing van minstens code geel voor de waarschuwingsregio van de gemeenschap bekend wordt, ongeacht of het toestel die zelf ophaalde of via synchronisatie ontving. Dezelfde waarschuwing SHALL maar één keer gemeld worden, ook na een herstart of opnieuw ophalen; een hoger niveau voor hetzelfde gebied SHALL opnieuw gemeld worden. Tikken op de melding SHALL het weerscherm openen.

#### Scenario: Waarschuwing via synchronisatie
- **WHEN** een hulpverlener zonder internet synchroniseert met een toestel dat net een oranje waarschuwing voor de regio heeft opgehaald
- **THEN** krijgt de hulpverlener een melding "Weerswaarschuwing: Code oranje" met soort en periode

#### Scenario: Geen dubbele melding
- **WHEN** het weer een uur later opnieuw wordt opgehaald en dezelfde waarschuwing nog geldt
- **THEN** komt er geen nieuwe melding

#### Scenario: Waarschuwing wordt zwaarder
- **WHEN** een gele waarschuwing voor wind voor de regio wordt opgeschaald naar oranje
- **THEN** krijgt iedereen opnieuw een melding
