## MODIFIED Requirements

### Requirement: Locatie delen
De app SHALL de locatie van elk lid elke minuut vastleggen en via synchronisatie delen, ook als de app op de achtergrond draait. Het interval SHALL vast zijn en niet door de gebruiker te wijzigen.

#### Scenario: Hulpverlener onderweg
- **WHEN** een hulpverlener met de app op de achtergrond fietst
- **THEN** wordt zijn locatie elke minuut vastgelegd en bij de volgende synchronisatie gedeeld
