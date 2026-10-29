# location-sharing Specification

## Purpose
Toont waar hulpverleners zich bevinden, zodat de coordinator en collega's weten wie waar is, ook als die informatie door beperkte verbindingen vertraagd binnenkomt.

## Requirements

### Requirement: Locatie delen
De app SHALL de locatie van elk lid standaard elke minuut vastleggen en via synchronisatie delen, ook als de app op de achtergrond draait. Het interval SHALL instelbaar zijn.

#### Scenario: Hulpverlener onderweg
- **WHEN** een hulpverlener met de app op de achtergrond fietst
- **THEN** wordt zijn locatie elke minuut vastgelegd en bij de volgende synchronisatie gedeeld

### Requirement: Locaties op de kaart
De laatst bekende locatie van ieder lid SHALL op de kaart worden getoond met naam en tijdstip.

#### Scenario: Coordinator bekijkt kaart
- **WHEN** de coordinator de kaart opent
- **THEN** ziet hij van ieder lid de laatst bekende locatie met naam

#### Scenario: Hulpverlener op de kaart aantikken
- **WHEN** iemand op de kaart een hulpverlener aantikt
- **THEN** verschijnt er een tekstballon bij die hulpverlener met de naam en hoe lang geleden de positie is bijgewerkt, en wordt er geen taak geopend

### Requirement: Verouderde locatie
Een locatie die ouder is dan een drempelwaarde SHALL grijs op de kaart worden getoond, met de ouderdom zichtbaar.

#### Scenario: Hulpverlener buiten bereik
- **WHEN** de laatst ontvangen locatie van een hulpverlener 47 minuten oud is
- **THEN** wordt hij grijs op de kaart getoond met de vermelding dat de locatie 47 minuten oud is

### Requirement: Locatie delen pauzeren
Een lid SHALL het delen van zijn locatie tijdelijk kunnen uitzetten; zijn laatst gedeelde locatie SHALL dan als verouderd worden getoond.

#### Scenario: Locatie uit
- **WHEN** een lid het delen van zijn locatie uitzet
- **THEN** worden geen nieuwe locaties gedeeld en wordt zijn laatste locatie na de drempelwaarde grijs getoond
