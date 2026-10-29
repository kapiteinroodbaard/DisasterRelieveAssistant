# weather-info Specification

## Purpose
Geeft alle leden een lokale weersverwachting, weerswaarschuwingen en zonsopgang- en ondergangstijden, ook zonder eigen internetverbinding, doordat een toestel dat even internet heeft ze ophaalt en deelt.

## Requirements

### Requirement: Weer ophalen bij internet
Wanneer een toestel internet heeft SHALL de app automatisch de lokale weersverwachting en geldende weerswaarschuwingen voor het gebied van de community ophalen, zonder API-key, en als communitydata delen.

#### Scenario: Even 4G-bereik
- **WHEN** een hulpverlener even 4G-bereik heeft
- **THEN** haalt zijn toestel het actuele weer en de waarschuwingen op en verspreiden die zich via synchronisatie naar de andere leden

### Requirement: Weersverwachting tonen
De app SHALL de meest recente weersverwachting tonen, met wanneer en door wie die werd opgehaald. Een verwachting die ouder is dan een drempelwaarde SHALL als verouderd gemarkeerd worden. De verwachting per uur en per dag SHALL als tabel met kolomkoppen en eenheden getoond worden.

#### Scenario: Tabel lezen
- **WHEN** een gebruiker de verwachting per uur bekijkt
- **THEN** staan boven de kolommen koppen (tijd, temperatuur, neerslag, wind, weer) en is uitgelegd wat de windwaarden betekenen

#### Scenario: Verouderd weerbericht
- **WHEN** het laatst gedeelde weerbericht een dag oud is
- **THEN** toont de app het weerbericht met de markering verouderd en het ophaaltijdstip

### Requirement: Weerswaarschuwingen
Geldende weerswaarschuwingen voor het gebied SHALL zichtbaar worden getoond met niveau, soort en geldigheidsperiode, met bronvermelding.

#### Scenario: Oranje waarschuwing voor wind
- **WHEN** een opgehaalde waarschuwing code oranje voor wind voor de regio bevat
- **THEN** toont de app deze waarschuwing opvallend met geldigheidsperiode

### Requirement: Zonsopgang en zonsondergang
De app SHALL de tijden van zonsopgang en zonsondergang voor de locatie tonen, ook zonder dat ooit weerdata is opgehaald.

#### Scenario: Geen internet sinds de ramp
- **WHEN** geen enkel toestel internet heeft gehad
- **THEN** toont de app toch de tijden van zonsopgang en zonsondergang van vandaag
