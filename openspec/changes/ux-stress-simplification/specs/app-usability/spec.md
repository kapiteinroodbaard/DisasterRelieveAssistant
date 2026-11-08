## ADDED Requirements

### Requirement: Terugkoppeling na een actie
Na elke actie die iets vastlegt (contact, status, behoefte, taak, markering, persoon) SHALL de app binnen een seconde een korte melding onderaan tonen die in gewone woorden zegt wat er is vastgelegd. De melding SHALL na enkele seconden vanzelf verdwijnen en het scherm niet blokkeren.

#### Scenario: Contact vastgelegd
- **WHEN** een hulpverlener op het persoonsscherm van Piet op "Gezien" tikt
- **THEN** verschijnt onderaan "✓ Gezien vastgelegd voor Piet"

#### Scenario: Status gewijzigd
- **WHEN** een hulpverlener de gezondheid van Ria op lichtgewond zet
- **THEN** verschijnt onderaan "✓ Ria: lichtgewond"

### Requirement: Ongedaan maken
De melding na een actie SHALL een knop "Ongedaan maken" hebben voor contact vastleggen, een statuswijziging, een markering of hulpaanbod verwijderen, afmelden van een taak en "Bezoek afronden". Ongedaan maken SHALL de toestand van vóór de actie herstellen, ook op andere toestellen na synchronisatie, of de actie niet doorvoeren.

#### Scenario: Per ongeluk gezien
- **WHEN** een hulpverlener per ongeluk op "Gezien" tikt en daarna op "Ongedaan maken"
- **THEN** heeft de persoon weer het laatste contact van daarvoor, op dit en op andere toestellen

#### Scenario: Markering per ongeluk verwijderd
- **WHEN** de auteur een markering verwijdert en binnen de melding op "Ongedaan maken" tikt
- **THEN** staat de markering weer op de kaart en zien andere leden hem niet verdwijnen

### Requirement: Startscherm Nu
De app SHALL een eerste tabblad "Nu" hebben dat bij het openen getoond wordt. Het SHALL bovenaan lokale weerswaarschuwingen tonen, daaronder de lopende taken van de gebruiker met per taak een knop "Klaar" en daaronder de eigen status met "Ik ben in orde" en "Meer doorgeven". Heeft de coordinator verzoeken die op een prioriteit wachten, dan SHALL "Nu" dat aantal tonen met een knop naar het overzicht.

#### Scenario: Hulpverlener met een taak opent de app
- **WHEN** een hulpverlener met de lopende taak "Water halen" de app opent
- **THEN** ziet hij op "Nu" de taak "Water halen" met een knop "Klaar", zonder eerst een ander tabblad te kiezen

#### Scenario: Weerswaarschuwing
- **WHEN** er een lokale oranje waarschuwing voor storm geldt
- **THEN** staat die bovenaan "Nu" en opent een tik het weerscherm

#### Scenario: Niets te doen
- **WHEN** de gebruiker geen lopende taken heeft en zijn status recent is
- **THEN** toont "Nu" "Je hebt geen taak" met een knop naar de taken die hij kan oppakken

### Requirement: Leesbare tekst
Gewone tekst SHALL minimaal 16sp zijn en hints minimaal 14sp, met een contrast van minimaal 4,5:1 (WCAG AA) in licht en donker thema. Informatie die de gebruiker nodig heeft om verder te kunnen (waarom een knop niet werkt, wat hij eerst moet doen) SHALL niet als hint maar als gekleurde kaart met icoon getoond worden. Uitleg op een scherm SHALL kort zijn; langere uitleg SHALL achter "Meer uitleg" staan.

#### Scenario: Aanmelden kan niet
- **WHEN** een hulpverlener die al het maximum aantal taken heeft een open taak opent
- **THEN** ziet hij een opvallende kaart met icoon "Je hebt al 2 taken. Rond eerst een taak af." in plaats van een kleine grijze regel

#### Scenario: Grote systeemletters
- **WHEN** de gebruiker de systeemletters op de grootste stand zet
- **THEN** blijven alle teksten, velden en knoppen volledig leesbaar en worden ze niet afgesneden

### Requirement: Aanraakdoelen
Elke knop, chip, icoonknop en elk aantikbaar kaartsymbool SHALL een aanraakgebied van minimaal 48×48dp hebben. Een tik op een kaartsymbool SHALL een scherm of paneel openen dat blijft staan, niet een melding die vanzelf verdwijnt.

#### Scenario: Filterknop op de kaart
- **WHEN** een gebruiker met handschoenen op de filterknop van de kaart tikt
- **THEN** opent het filter bij de eerste poging

#### Scenario: Hoofdkwartier aantikken
- **WHEN** een gebruiker op het hoofdkwartier op de kaart tikt
- **THEN** opent een paneel met naam en adres dat blijft staan tot hij het sluit

### Requirement: Eén blokkerende melding tegelijk
De app SHALL nooit meer dan één blokkerende dialoog tegelijk tonen. Volgorde: (1) eigen status doorgeven, (2) een toewijzing boven de takenlimiet, (3) "Wie ben jij?". Problemen met de telefoon (Bluetooth, wifi, locatie, batterij) SHALL niet blokkeren maar als statusbalk getoond worden.

#### Scenario: Meerdere meldingen bij het opstarten
- **WHEN** bij het openen van de app de eigen status verouderd is, er een toewijzing boven de limiet wacht en Bluetooth uitstaat
- **THEN** ziet de gebruiker eerst alleen "Hoe gaat het met jou?", daarna de toewijzing, en de hele tijd de statusbalk over Bluetooth

### Requirement: Hoofdactie altijd zichtbaar
Op schermen met één hoofdactie (taak, adresbezoek, persoon invoeren, wizard-stap) SHALL die actie als knop over de volle breedte vast onderaan het scherm staan, zichtbaar zonder te scrollen. Knoppen SHALL een werkwoord bevatten dat zegt wat er gebeurt. Een knop die per ongeluk tikken op een tegengestelde actie uitlokt, SHALL niet direct naast de hoofdactie staan.

#### Scenario: Taak afronden op een kleine telefoon
- **WHEN** een hulpverlener op een kleine telefoon een taak opent waarvoor hij is aangemeld
- **THEN** staat "Klaar" onderaan in beeld zonder te scrollen, en staat "Ik stop hiermee" niet ernaast

### Requirement: Betekenis niet alleen in kleur
Status, ernst en prioriteit SHALL naast kleur ook met tekst of een icoon zichtbaar zijn. De kaart SHALL een legenda hebben die uitlegt wat de huissymbolen (bewoond, deels bekend, verlaten, onbekend), de ernstkleuren en de symbolen van hulpverleners betekenen.

#### Scenario: Kleurenblinde gebruiker
- **WHEN** een kleurenblinde gebruiker de lijst Mensen bekijkt
- **THEN** kan hij aan tekst of icoon zien wie zorg nodig heeft, zonder op kleur te vertrouwen

#### Scenario: Legenda openen
- **WHEN** een gebruiker op de kaart op de legendaknop tikt
- **THEN** ziet hij per huissymbool en kleur wat het betekent

### Requirement: Eenduidige woorden
De app SHALL voor elk begrip één woord gebruiken volgens een vaste woordenlijst, in alle schermen, meldingen en de helptekst. Het SHALL "gemeenschap" zijn (niet "community") en "coordinator" (niet "beheerder"). Technische termen (sync, peer, inzet, uitgaand/inkomend) SHALL buiten het synchronisatiescherm niet voorkomen.

#### Scenario: Rol tonen
- **WHEN** een lid met coordinatorrechten de app opent
- **THEN** staat in de bovenbalk "Coordinator" en nergens in de app "Beheerder"

#### Scenario: Synchronisatiestatus in de bovenbalk
- **WHEN** het toestel twee minuten geleden gegevens uitwisselde
- **THEN** staat in de bovenbalk "Bijgewerkt 2 min geleden" in plaats van "Laatste sync"

### Requirement: Volgorde van het tabblad Meer
Het tabblad Meer SHALL de onderdelen ordenen op hoe vaak ze tijdens een ramp nodig zijn: eerst Weer en Synchronisatie, daarna Hulpverleners en Offline kaarten, daarna Instellingen en Hulp, en als laatste App delen en Over.

#### Scenario: Weer opzoeken
- **WHEN** een gebruiker het tabblad Meer opent
- **THEN** staat Weer bovenaan
