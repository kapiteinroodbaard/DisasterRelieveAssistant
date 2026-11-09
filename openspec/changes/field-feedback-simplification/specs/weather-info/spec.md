## MODIFIED Requirements

### Requirement: Zonsopgang en zonsondergang
De app SHALL de tijden van zonsopgang en zonsondergang voor de locatie tonen, ook zonder dat ooit weerdata is opgehaald, op het weerscherm en met een icoon in het weerkaartje op het startscherm Nu.

#### Scenario: Geen internet sinds de ramp
- **WHEN** geen enkel toestel internet heeft gehad
- **THEN** toont de app toch de tijden van zonsopgang en zonsondergang van vandaag, ook op Nu

## ADDED Requirements

### Requirement: Weer op het startscherm
Het startscherm Nu SHALL bovenaan een klein weerkaartje tonen met het weer van het huidige uur (icoon, temperatuur, omschrijving), neerslag en wind, en zon op en onder. Is het weerbericht verouderd, dan SHALL dat in het kaartje staan; is er nog geen weerbericht, dan SHALL het kaartje zeggen dat het wordt opgehaald zodra een telefoon internet heeft. Aantikken SHALL het weerscherm openen.

#### Scenario: Weer in één oogopslag
- **WHEN** een hulpverlener de app opent en er een recent weerbericht is
- **THEN** ziet hij op Nu zonder verder te tikken temperatuur, neerslag, wind en zon op/onder
