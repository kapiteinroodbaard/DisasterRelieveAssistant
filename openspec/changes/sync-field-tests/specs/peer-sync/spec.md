## ADDED Requirements

### Requirement: Gemengde verbindingswegen
Toestellen in één gemeenschap SHALL niet dezelfde verbindingsweg hoeven te gebruiken. Elk toestel SHALL tegelijk alle
verbindingswegen gebruiken die het op dat moment heeft, en per peer de snelste gemeenschappelijke weg kiezen. Twee
toestellen zonder gemeenschappelijke weg SHALL elkaars wijzigingen ontvangen via een derde toestel dat met beide een
weg deelt.

#### Scenario: Drie toestellen, drie verschillende wegen
- **WHEN** toestel A Wi-Fi Aware en Bluetooth aan heeft, toestel B alleen Bluetooth en toestel C alleen Wi-Fi Aware, en op B een wijziging wordt gemaakt
- **THEN** synchroniseert A met B via Bluetooth en met C via Wi-Fi Aware, en komt de wijziging van B binnen enkele minuten op C aan

#### Scenario: Verbindingsweg valt weg
- **WHEN** twee toestellen via het wifi-netwerk synchroniseren en een van beide de wifi uitzet terwijl Bluetooth aan staat
- **THEN** synchroniseren ze verder via Bluetooth, en weer via het wifi-netwerk zodra de wifi terug is, zonder dat de inzet opnieuw gestart wordt

### Requirement: Grote bestanden via Bluetooth
Foto's en kaartpakketten SHALL ook via Bluetooth volledig overgedragen kunnen worden. Tijdens zo'n overdracht SHALL
nieuwe communitywijzigingen voorgaan, en na een onderbreking SHALL de overdracht verdergaan bij de ontbrekende delen.

#### Scenario: Foto via Bluetooth
- **WHEN** twee toestellen alleen via Bluetooth verbonden zijn en op een ervan een foto bij een markering wordt toegevoegd
- **THEN** is de foto na afloop van de overdracht op het andere toestel te zien

#### Scenario: Bluetooth onderbroken tijdens kaartoverdracht
- **WHEN** een kaartpakket via Bluetooth wordt overgedragen en Bluetooth halverwege uit en weer aan gaat
- **THEN** gaat de overdracht verder vanaf de ontbrekende delen en niet vanaf het begin

### Requirement: Synchronisatie op de achtergrond
Tijdens een actieve inzet SHALL het toestel blijven synchroniseren met vergrendeld scherm en in de energiebesparende
slaapstand van Android (Doze), zodat een telefoon in een zak of tas wijzigingen blijft ontvangen en doorgeven.

#### Scenario: Telefoon een uur in de zak
- **WHEN** een toestel met actieve inzet een uur met het scherm uit en niet aan de lader ligt, en op een toestel in de buurt een wijziging wordt gemaakt
- **THEN** heeft het eerste toestel die wijziging binnen enkele minuten, zonder dat iemand het scherm aanzet

### Requirement: Samenwerking tussen app-versies
Toestellen met verschillende app-versies binnen dezelfde MAJOR-versie SHALL met elkaar synchroniseren. Een toestel
SHALL events van een type dat het niet kent bewaren en doorgeven aan andere toestellen, zonder ze te tonen.

#### Scenario: Oudere en nieuwere versie
- **WHEN** een toestel met de vorige MINOR-versie en een toestel met de huidige versie synchroniseren
- **THEN** komen wijzigingen in beide richtingen aan

#### Scenario: Nieuw eventtype via een oudere versie
- **WHEN** een toestel met de huidige versie een event van een nieuw type maakt, dit via een toestel met een oudere versie bij een derde toestel met de huidige versie komt
- **THEN** heeft het derde toestel het event, en toont het oudere toestel het niet maar blijft het verder werken
