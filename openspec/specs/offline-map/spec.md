# offline-map Specification

## Purpose
Biedt een volledig offline bruikbare OpenStreetMap-kaart met adreszoekfunctie, die vóór een ramp door één persoon gedownload wordt en daarna tussen leden wordt gedeeld.

## Requirements

### Requirement: Kaartpakket downloaden
Een gebruiker met internet SHALL een gebied op de kaart kunnen selecteren en daarvoor een kaartpakket downloaden, bestaande uit OpenStreetMap-kaarttegels en een adresindex van dat gebied. Er SHALL geen API-key of account nodig zijn.

#### Scenario: Gebied downloaden voor de ramp
- **WHEN** een gebruiker met internet een kader rond zijn stad tekent en op downloaden drukt
- **THEN** downloadt de app de kaarttegels en adressen van dat gebied als één kaartpakket en toont het de grootte en voortgang

### Requirement: Kaartpakket delen via synchronisatie
Kaartpakketten SHALL als onderdeel van de communitydata naar alle leden synchroniseren, via elke beschikbare verbindingsweg inclusief Bluetooth.

#### Scenario: Nieuw lid krijgt de kaart
- **WHEN** een nieuw lid zonder kaart synchroniseert met een lid dat een kaartpakket heeft
- **THEN** ontvangt het nieuwe lid het kaartpakket zonder internet

### Requirement: Overzicht eerst
Bij de overdracht van een kaartpakket SHALL het overzichtsniveau van de kaart eerst bruikbaar zijn, voordat de gedetailleerde niveaus zijn overgedragen.

#### Scenario: Trage Bluetooth-overdracht
- **WHEN** een kaartpakket via Bluetooth wordt overgedragen
- **THEN** kan de ontvanger de stad al op overzichtsniveau bekijken voordat de straatdetails binnen zijn

### Requirement: Versies van kaartpakketten
Als er voor hetzelfde gebied meerdere kaartpakketten bestaan SHALL het nieuwste gebruikt worden. Kaartpakketten van verschillende gebieden SHALL naast elkaar gebruikt kunnen worden.

#### Scenario: Twee downloads van hetzelfde gebied
- **WHEN** een toestel twee kaartpakketten van hetzelfde gebied heeft met verschillende downloaddatum
- **THEN** toont de app de kaart uit het nieuwste pakket

### Requirement: Offline adres zoeken
De app SHALL zonder internet op adres (straat en huisnummer, plaats) kunnen zoeken binnen beschikbare kaartpakketten en de kaart naar het gevonden adres verplaatsen.

#### Scenario: Zoeken op adres
- **WHEN** een gebruiker zonder internet "Kerkstraat 12" zoekt
- **THEN** toont de app de overeenkomende adressen en verplaatst de kaart naar het gekozen adres

### Requirement: Adres bij punt op de kaart
Bij het kiezen van een punt op de kaart SHALL de app het dichtstbijzijnde adres uit de adresindex voorstellen.

#### Scenario: Huis pinnen op de kaart
- **WHEN** een gebruiker op een gebouw op de kaart tikt om een huis toe te voegen
- **THEN** vult de app het dichtstbijzijnde adres in als voorstel

### Requirement: Bronvermelding
De kaart SHALL de vereiste OpenStreetMap-bronvermelding tonen.

#### Scenario: Kaart bekijken
- **WHEN** de kaart getoond wordt
- **THEN** is de OpenStreetMap-bronvermelding zichtbaar

### Requirement: Beginpositie van de kaart
De kaart SHALL bij het openen centreren op de huidige of laatst bekende positie van het toestel, op straatniveau (zoom 15). Zonder bekende positie SHALL de kaart de locatie van de gemeenschap, een huis of het midden van het nieuwste kaartpakket tonen, en zodra er een positie is daarheen gaan, tenzij de gebruiker de kaart al zelf verschoven heeft. Een eerder bekeken kaartpositie in dezelfde sessie gaat voor.

#### Scenario: Kaart openen
- **WHEN** een gebruiker de app opent en het toestel een laatst bekende positie heeft
- **THEN** toont de kaart die positie op straatniveau, ook als die buiten het midden van het kaartpakket ligt

#### Scenario: Nog geen positie
- **WHEN** er bij het openen nog geen positie bekend is en de gebruiker de kaart niet aanraakt
- **THEN** toont de kaart eerst de locatie van de gemeenschap en gaat hij naar de eigen positie zodra die bepaald is
