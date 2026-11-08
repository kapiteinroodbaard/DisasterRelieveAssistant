## MODIFIED Requirements

### Requirement: Taakeigenschappen als dropdown
In het taakscherm SHALL een coordinator de status, de prioriteit, het maximum aantal hulpverleners en de toewijzing elk met een dropdown wijzigen in plaats van met aparte knoppen of dialogen. De status-dropdown SHALL alleen overgangen aanbieden die bestaan (een verzoek open maken door een prioriteit te kiezen, een taak afronden met optionele opmerking). Het maximum aantal hulpverleners SHALL pas te kiezen zijn als de taak een prioriteit heeft. Hulpverleners SHALL dezelfde eigenschappen alleen-lezen zien; aanmelden, afmelden, afronden en vragen hoe het gaat blijven acties.

#### Scenario: Prioriteit wijzigen
- **WHEN** de coordinator in het taakscherm de dropdown Prioriteit opent en Levensbedreigend kiest
- **THEN** heeft de taak direct die prioriteit, zonder extra dialoog of opslaan-knop, en bevestigt een melding de wijziging

#### Scenario: Toewijzen via dropdown
- **WHEN** de coordinator in de dropdown Toewijzen "Jan (1/2 taken)" kiest
- **THEN** is de taak aan Jan toegewezen en staat Jan bij de aangemelde hulpverleners

#### Scenario: Hulpverlener ziet geen dropdowns
- **WHEN** een hulpverlener die geen coordinator is een taak opent
- **THEN** ziet hij status, prioriteit, hulpverleners en toewijzing als tekst, zonder dropdown

### Requirement: Verzoeken voor de coordinator
Coordinators SHALL een overzicht "Beoordelen" hebben met alle taken die nog op een prioriteit wachten, oudste eerst, met per verzoek hoe lang het al wacht. Het overzicht en het taakscherm van een verzoek SHALL duidelijk maken dat het verzoek nog niet door hulpverleners opgepakt kan worden en op de beslissing van de coordinator wacht. Het aantal verzoeken SHALL zichtbaar zijn zonder het overzicht te openen.

#### Scenario: Nieuwe hulpvraag komt binnen
- **WHEN** na synchronisatie een nieuwe behoefte "onderdak" voor Ria binnenkomt
- **THEN** staat die in het overzicht "Beoordelen" van de coordinator, met de uitleg dat hulpverleners het pas zien na het kiezen van een prioriteit

#### Scenario: Verzoek openen
- **WHEN** de coordinator een verzoek opent
- **THEN** ziet hij bovenaan "Nog beoordelen – kies een prioriteit" en kan hij direct een prioriteit kiezen

### Requirement: Open en bezig voor de coordinator
Het coordinatoroverzicht SHALL precies drie tabbladen hebben: "Beoordelen", "Open" (geprioriteerd, nog niemand aangemeld) en "Bezig" (minstens één hulpverlener aangemeld). Een filter "Alleen mijn taken" SHALL op Open en Bezig werken; afgeronde taken en het logboek SHALL via een menu bereikbaar zijn, met het aantal nieuwe logboekregels zichtbaar op de menuknop. Bij open taken SHALL zichtbaar zijn hoe lang ze al open staan, gesorteerd op prioriteit en daarna langst wachtend; een taak die langer dan een uur open staat SHALL opvallend gemarkeerd worden. Bij taken die bezig zijn SHALL zichtbaar zijn wie eraan werkt. De knop voor een nieuwe taak SHALL een tekstlabel "Taak" hebben.

#### Scenario: Taak blijft liggen
- **WHEN** een taak met prioriteit Hoog al anderhalf uur open staat zonder dat iemand zich aanmeldt
- **THEN** staat hij onder "Open" met "open sinds 1 u 30 min" in de waarschuwingskleur met een waarschuwingsicoon

#### Scenario: Taak wordt opgepakt
- **WHEN** Pieter zich aanmeldt voor een open taak en zijn toestel synchroniseert met dat van de coordinator
- **THEN** verhuist de taak bij de coordinator van "Open" naar "Bezig" met "Bezig: Pieter"

#### Scenario: Afmelden maakt weer open
- **WHEN** de enige hulpverlener zich afmeldt van een taak die bezig was
- **THEN** staat de taak weer onder "Open" en telt de open-tijd vanaf het afmelden

#### Scenario: Alle tabbladen in beeld
- **WHEN** de coordinator het takenoverzicht op een smalle telefoon opent
- **THEN** zijn alle drie de tabbladen zichtbaar zonder horizontaal te scrollen

#### Scenario: Logboek met nieuwe regels
- **WHEN** er sinds het vorige bezoek drie nieuwe logboekregels van anderen zijn
- **THEN** toont de menuknop een teken met 3 en opent het menu het logboek

### Requirement: Prioriteit en maximum aantal hulpverleners
Een coordinator SHALL per taak een prioriteit en een maximum aantal hulpverleners instellen en wijzigen. Open taken SHALL voor hulpverleners op prioriteit gesorteerd zijn. De vijf prioriteiten SHALL in de UI heten: Levensbedreigend, Hoog, Gemiddeld, Laag, Zeer laag, elk met een eigen icoon naast de kleur; codes als "P1" SHALL niet getoond worden. Een taak "status opnemen" SHALL bij ontstaan prioriteit Hoog en maximaal 1 hulpverlener hebben, zodat hij zonder tussenkomst van de coordinator open is; behoeftetaken en gemeenschapstaken SHALL als verzoek beginnen.

#### Scenario: Herprioriteren
- **WHEN** de coordinator de taak bij het ingestorte huis de hoogste prioriteit en maximaal 6 hulpverleners geeft
- **THEN** staat die taak na synchronisatie bovenaan bij hulpverleners met "Levensbedreigend" en 6 plaatsen

#### Scenario: Status opnemen direct oppakbaar
- **WHEN** er automatisch een taak "status opnemen" ontstaat voor Kerkstraat 4 en de coordinator er niets mee doet
- **THEN** staat de taak na synchronisatie bij hulpverleners onder "Kun je oppakken" met prioriteit Hoog en 0/1 hulpverleners

#### Scenario: Coordinator past standaard aan
- **WHEN** de coordinator een taak "status opnemen" op Laag met maximaal 2 hulpverleners zet
- **THEN** geldt die prioriteit en dat maximum voor die taak

### Requirement: Aanmelden en afmelden
Een hulpverlener SHALL zich op een open of lopende taak kunnen aanmelden met "Ik doe dit" zolang het maximum lokaal niet bereikt is, en zich kunnen afmelden met "Ik stop hiermee". "Ik stop hiermee" SHALL niet naast "Klaar" staan en SHALL met "Ongedaan maken" teruggedraaid kunnen worden. Voor iedereen SHALL zichtbaar zijn wie op een taak is aangemeld.

#### Scenario: Twee hulpverleners op één taak
- **WHEN** twee hulpverleners zich op dezelfde taak aanmelden
- **THEN** ziet zowel de coordinator als iedere hulpverlener beide namen bij de taak

#### Scenario: Per ongeluk afgemeld
- **WHEN** een hulpverlener op "Ik stop hiermee" tikt en daarna in de melding op "Ongedaan maken"
- **THEN** staat hij weer op de taak en ziet de coordinator na synchronisatie geen afmelding
