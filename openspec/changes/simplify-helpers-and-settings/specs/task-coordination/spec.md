## MODIFIED Requirements

### Requirement: Takenlimiet
Een hulpverlener SHALL op maximaal het ingestelde aantal taken tegelijk zijn aangemeld (de takenlimiet). De takenlimiet SHALL een instelling voor de hele gemeenschap zijn die alleen een coordinator op het scherm Gemeenschap kan wijzigen, met een waarde van 1 tot en met 10 en standaard 2. Heeft een hulpverlener de takenlimiet bereikt, dan SHALL hij geen taken meer te zien krijgen die hij kan oppakken, totdat hij een taak afrondt of zich afmeldt. Een verlaagde limiet SHALL niemand afmelden.

#### Scenario: Derde taak oppakken
- **WHEN** bij takenlimiet 2 een hulpverlener met 2 lopende taken de takenlijst opent
- **THEN** ziet hij zijn 2 taken met de opties afronden of afmelden en geen taken om op te pakken

#### Scenario: Andere taak openen bij volle takenlimiet
- **WHEN** bij takenlimiet 2 een hulpverlener met 2 lopende taken via de kaart of een huis een andere open taak opent
- **THEN** is de knop "Aanmelden" zichtbaar maar uitgeschakeld, met de melding dat hij het maximum aantal taken al heeft

#### Scenario: Coordinator verhoogt de takenlimiet
- **WHEN** een coordinator op het scherm Gemeenschap de takenlimiet op 3 zet en een hulpverlener met 2 lopende taken daarna synchroniseert
- **THEN** ziet die hulpverlener weer taken om op te pakken en staat er "Mijn taken (2/3)"

#### Scenario: Hulpverlener kan de limiet niet wijzigen
- **WHEN** een hulpverlener die geen coordinator is Meer opent
- **THEN** ziet hij geen scherm Gemeenschap en geen wijzigbare takenlimiet, en een door hem uitgegeven wijziging wordt door alle toestellen genegeerd
