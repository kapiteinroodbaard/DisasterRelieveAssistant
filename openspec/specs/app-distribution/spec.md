# app-distribution Specification

## Purpose
Maakt het mogelijk de app te installeren op toestellen van nieuwe hulpverleners wanneer er geen internet of app-winkel bereikbaar is, door de app van toestel tot toestel door te geven.

## Requirements

### Requirement: App delen via lokaal wifi
De app SHALL zijn eigen installatiebestand kunnen aanbieden via een lokaal wifi-netwerk, waarbij een QR-code de ontvanger naar de download leidt. Als er geen wifi-netwerk is SHALL de app daarvoor een eigen lokaal wifi-netwerk kunnen opzetten.

#### Scenario: Delen op de wifi van de gemeenschapslocatie
- **WHEN** een lid "App delen" kiest terwijl hij verbonden is met een wifi-netwerk
- **THEN** toont de app een QR-code waarmee een ander toestel op hetzelfde netwerk het installatiebestand kan downloaden via de browser

#### Scenario: Delen zonder wifi-netwerk
- **WHEN** een lid "App delen" kiest zonder wifi-netwerk
- **THEN** zet de app een lokaal wifi-netwerk op en toont QR-codes om daarmee te verbinden en het installatiebestand te downloaden

### Requirement: Installatie-instructie
Bij het delen SHALL de app een korte instructie tonen voor het installeren van een app buiten een app-winkel om.

#### Scenario: Ontvanger weet niet hoe te installeren
- **WHEN** het installatiebestand gedeeld wordt
- **THEN** ziet de deler een stapsgewijze instructie die hij aan de ontvanger kan laten zien

### Requirement: Delen zonder lidmaatschap
Het delen van de app SHALL los staan van het lidmaatschap: de ontvanger krijgt alleen het installatiebestand en geen communitydata.

#### Scenario: App delen met een niet-lid
- **WHEN** de app gedeeld wordt met iemand die nog geen lid is
- **THEN** ontvangt die alleen de app en moet hij nog worden toegelaten om communitydata te krijgen

### Requirement: Versie zichtbaar
De app SHALL een scherm "Over Rampenhulp" hebben (via Meer en via Instellingen) met de versie (versionName en build), de licentie en de databronnen, zodat leden kunnen vergelijken of hun toestellen dezelfde versie draaien.

#### Scenario: Versies vergelijken
- **WHEN** twee leden willen weten of ze dezelfde app hebben
- **THEN** lezen ze onder Meer → Over Rampenhulp elk hun versie af
