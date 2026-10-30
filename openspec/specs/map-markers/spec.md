# map-markers Specification

## Purpose
Laat leden belangrijke waarnemingen op de gedeelde kaart vastleggen, zoals afgesloten wegen, branden, oplaadplekken en ingestorte bruggen, en foto's van de situatie op een plek pinnen.

## Requirements

### Requirement: Kaartmarkering plaatsen
Elk lid SHALL een markering op de kaart kunnen plaatsen met een type uit een vaste lijst (o.a. weg afgesloten, brand, oplaadplek, brug ingestort, checkpoint, staat onder water), een naam en een optionele vrije tekst.

#### Scenario: Ingestorte brug markeren
- **WHEN** een hulpverlener bij een brug de markering "brug ingestort" plaatst met naam "Brug Molenweg"
- **THEN** zien alle leden na synchronisatie die markering op die plek

### Requirement: Weergave van markeringen
Een markering SHALL op de kaart worden getoond als icoon van het type, of als miniatuur van de foto bij een fotomarkering, met de naam onder het icoon. Aanklikken SHALL de details tonen met de vrije tekst, de auteur en het tijdstip.

#### Scenario: Markering aanklikken
- **WHEN** een gebruiker op een markering tikt
- **THEN** ziet hij type, naam, vrije tekst, wie hem plaatste en wanneer

### Requirement: Foto op de kaart pinnen
Elk lid SHALL een foto op een locatie kunnen pinnen met een naam en vrije tekst. De foto SHALL na aanklikken op volledig scherm bekeken en vergroot kunnen worden met voldoende detail om de situatie te beoordelen.

#### Scenario: Foto van kapotte brug
- **WHEN** een hulpverlener een foto van een kapotte brug op de kaart pint
- **THEN** zien andere leden na synchronisatie een miniatuur met naam op de kaart en kunnen ze de foto vergroten

#### Scenario: Foto met de camera zonder eerdere toestemming
- **WHEN** een lid voor het eerst "Camera" kiest en de app nog geen cameratoestemming heeft
- **THEN** vraagt de app eerst om toestemming en opent daarna de camera, zonder af te sluiten

### Requirement: Compressie van foto's
Foto's SHALL voor opslag en synchronisatie verkleind en gecomprimeerd worden zodat ze snel overgedragen worden, terwijl de inhoud bij vergroten herkenbaar blijft.

#### Scenario: Foto van de camera
- **WHEN** een gebruiker een foto van 10 MB maakt
- **THEN** slaat de app een gecomprimeerde versie op die een fractie van die grootte is en gesynchroniseerd wordt

### Requirement: Markering bijwerken en verwijderen
Leden SHALL de vrije tekst van een markering kunnen aanvullen; de auteur en beheerders SHALL een markering kunnen verwijderen.

#### Scenario: Weg weer open
- **WHEN** de auteur een markering "weg afgesloten" verwijdert omdat de weg weer open is
- **THEN** verdwijnt de markering na synchronisatie bij alle leden

### Requirement: Opvangplekken als verblijfplaats
Markeringen van het type onderdak/opvang, verzamelpunt en EHBO-post SHALL kiesbaar zijn als verblijfplaats van een persoon. Zo'n markering SHALL op de kaart en in de details het aantal personen tonen dat er verblijft, en vanuit de details naar het gefilterde overzicht Mensen leiden.

#### Scenario: Sporthal vult zich
- **WHEN** 23 personen als verblijf de opvangmarkering "Sporthal" hebben
- **THEN** toont de markering op de kaart "Sporthal (23)" en opent het aantikken de lijst van die 23 personen

#### Scenario: Opvang opgeheven
- **WHEN** de markering "Sporthal" wordt verwijderd terwijl er nog personen verblijven
- **THEN** krijgen die personen verblijf "onbekend" met de toelichting dat de opvangplek is opgeheven
