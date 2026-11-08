# Spec Delta

## ADDED Requirements

### Requirement: Contactlijst doorzoeken en selecteren
De controlelijst van de import SHALL standaard geen enkel contact geselecteerd hebben; de coordinator SHALL zelf aanvinken wie geïmporteerd wordt. De lijst SHALL alfabetisch op achternaam gesorteerd zijn, zonder onderscheid tussen hoofdletters en accenten, waarbij een contact zonder achternaam op voornaam meegesorteerd wordt. De lijst SHALL een zoekveld op naam hebben dat alle contacten doorzoekt, ook die zonder thuisadres. Een selectie SHALL behouden blijven bij zoeken, filteren en wisselen van filter.

#### Scenario: Niets standaard geselecteerd
- **WHEN** de coordinator de import opent
- **THEN** is geen enkel contact aangevinkt en staat "Importeer gereed" op 0

#### Scenario: Alfabetische volgorde
- **WHEN** de contacten "Émile Bakker", "Anna van der Berg", "Piet" (zonder achternaam) en "Cor Aalbers" zijn
- **THEN** staan ze in de volgorde Aalbers, Bakker, Piet, van der Berg

#### Scenario: Zoeken behoudt selectie
- **WHEN** de coordinator Piet Jansen aanvinkt, daarna "Ria" in het zoekveld typt en Ria Smit aanvinkt en het zoekveld leegt
- **THEN** zijn Piet Jansen en Ria Smit nog steeds aangevinkt

#### Scenario: Zoeken vindt contact zonder adres
- **WHEN** een contact Jan de Vries geen thuisadres heeft en de coordinator "vries" typt
- **THEN** verschijnt Jan de Vries in de lijst, ook al staat de chip "Met adres" aan

### Requirement: Filteren op adres en selectie
De lijst SHALL drie filters hebben: "Met adres" (alleen contacten met een thuisadres), "Alle" en "Geselecteerd (n)" met het aantal geselecteerde contacten. Zonder zoekopdracht SHALL "Met adres" het standaardfilter zijn. Met een zoekopdracht SHALL het adresfilter niet gelden. "Selecteer zichtbare" SHALL alle zichtbare contacten selecteren die niet al in Mensen staan; "Wis selectie" SHALL de selectie leegmaken.

#### Scenario: Standaard alleen contacten met adres
- **WHEN** van 1000 contacten er 100 een thuisadres hebben en de coordinator de import opent
- **THEN** toont de lijst 100 contacten en staat de chip "Met adres" aan

#### Scenario: Zichtbare selecteren
- **WHEN** de coordinator bij de chip "Met adres" op "Selecteer zichtbare" tikt
- **THEN** zijn de 100 zichtbare contacten geselecteerd, behalve die al in Mensen staan

#### Scenario: Geselecteerd nalopen
- **WHEN** er 12 contacten geselecteerd zijn en de coordinator de chip "Geselecteerd (12)" kiest
- **THEN** toont de lijst precies die 12 contacten, ongeacht of ze een thuisadres hebben

#### Scenario: Selectie wissen
- **WHEN** de coordinator op "Wis selectie" tikt
- **THEN** is geen contact meer geselecteerd en toont "Geselecteerd" 0

## MODIFIED Requirements

### Requirement: Controlelijst bij importeren
Vóór het opslaan SHALL de coordinator een controlelijst zien. Een geselecteerd contact dat niet gevonden is, geen thuisadres heeft of gecontroleerd moet worden SHALL pas geïmporteerd worden nadat de coordinator een adres uit de index kiest, een punt op de kaart prikt of het gevonden adres bevestigt; anders deselecteert hij het. "Importeer gereed (N)" SHALL alleen de geselecteerde regels opslaan die klaar zijn; de overige blijven in de lijst staan.

#### Scenario: Niet gevonden adres oplossen
- **WHEN** "Nieuweweg 9, Assen" niet in de index staat en de coordinator het punt op de kaart prikt
- **THEN** wordt de regel gereed en wordt de persoon met het geprikte adres geïmporteerd

#### Scenario: Gedeeltelijk importeren
- **WHEN** van 200 geselecteerde contacten er 180 gereed zijn en de coordinator op "Importeer gereed (180)" tikt
- **THEN** bestaan die 180 personen in Mensen en staan de 20 andere nog in de controlelijst

#### Scenario: Contact uitvinken
- **WHEN** de coordinator een geselecteerd contact deselecteert
- **THEN** wordt dat contact niet geïmporteerd, ook niet als het adres gevonden is
