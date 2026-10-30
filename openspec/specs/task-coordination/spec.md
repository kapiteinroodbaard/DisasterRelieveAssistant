# task-coordination Specification

## Purpose
Geeft de coordinator overzicht en regie: taken uit huizen, hulpvragen en communitywerk prioriteren, zien wie waaraan werkt, en hulpverleners gefocust houden met een WIP-limiet.

## Requirements

### Requirement: Taakomschrijving door de coordinator
Elke taak SHALL, ongeacht het type, een omschrijving hebben die een beheerder kan toevoegen of wijzigen, zodat hulpverleners weten wat er precies moet gebeuren. Hulpverleners SHALL de omschrijving zien maar niet kunnen wijzigen.

#### Scenario: Notitie bij een hulpvraag
- **WHEN** de coordinator bij hulpvraag "Water nodig" de omschrijving "Twee jerrycans, achterom aanbellen" zet
- **THEN** zien alle hulpverleners na synchronisatie die omschrijving bij de taak

### Requirement: Takenlevenscyclus
Een taak SHALL de statussen nieuw, open, in uitvoering en afgerond kennen. Een nieuwe taak SHALL open worden zodra een beheerder er een prioriteit aan geeft. Een taak SHALL in uitvoering zijn zolang er minstens één hulpverlener is aangemeld.

#### Scenario: Taak wordt opgepakt
- **WHEN** een hulpverlener zich aanmeldt op een open taak
- **THEN** krijgt de taak status in uitvoering

#### Scenario: Laatste hulpverlener meldt af
- **WHEN** de enige aangemelde hulpverlener zich afmeldt zonder af te ronden
- **THEN** wordt de taak weer open

### Requirement: Nieuwe meldingen voor de coordinator
Beheerders SHALL een overzicht hebben van nieuwe, nog niet geprioriteerde taken.

#### Scenario: Nieuwe hulpvraag komt binnen
- **WHEN** na synchronisatie een nieuwe hulpvraag binnenkomt
- **THEN** staat die bovenaan in het overzicht "nieuw" van de coordinator

### Requirement: Logboek voor de coordinator
Beheerders SHALL een logboek hebben met de wijzigingen in de gemeenschap, nieuwste eerst: taken (aangemaakt, geprioriteerd, opgepakt, toegewezen, afgemeld, update, afgerond, statusupdate gevraagd), hulpvragen, kaartmarkeringen en kaartpakketten, huiswijzigingen en ledenbeheer. Elke regel SHALL de naam van de auteur en het tijdstip tonen, filterbaar zijn per categorie (taken, kaart, huizen, gemeenschap) en naar het betrokken item leiden. Het logboek SHALL uit het eventlog worden afgeleid en alleen wijzigingen bevatten die de projectie werkelijk doorvoert. Regels van anderen die sinds het vorige bezoek binnenkwamen SHALL als nieuw gemarkeerd worden.

#### Scenario: Hulpverlener neemt een taak op zich
- **WHEN** Pieter zich aanmeldt voor taak "Water halen" en zijn toestel synchroniseert met dat van de coordinator
- **THEN** staat in het logboek van de coordinator "Pieter nam taak op zich: Water halen", gemarkeerd als nieuw

#### Scenario: Markering geplaatst
- **WHEN** Jan een markering "Brand" op de kaart plaatst
- **THEN** staat "Jan plaatste een markering op de kaart: Brand" in het logboek en opent een tik de markering

#### Scenario: Geweigerde wijziging
- **WHEN** een niet-beheerder een communitytaak probeert aan te maken
- **THEN** verschijnt die niet in het logboek

### Requirement: Prioriteit en maximum aantal hulpverleners
Een beheerder SHALL per taak een prioriteit en een maximum aantal hulpverleners instellen en wijzigen. Open taken SHALL voor hulpverleners op prioriteit gesorteerd zijn. De vijf prioriteiten SHALL heten: P1 – Levensbedreigend, P2 – Hoog, P3 – Gemiddeld, P4 – Laag, P5 – Zeer laag.

#### Scenario: Herprioriteren
- **WHEN** de coordinator de taak bij het ingestorte huis de hoogste prioriteit en maximaal 6 hulpverleners geeft
- **THEN** staat die taak na synchronisatie bovenaan bij hulpverleners met 6 plaatsen

### Requirement: Aanmelden en afmelden
Een hulpverlener SHALL zich op een open of lopende taak kunnen aanmelden zolang het maximum lokaal niet bereikt is, en zich kunnen afmelden. Voor iedereen SHALL zichtbaar zijn wie op een taak is aangemeld.

#### Scenario: Twee hulpverleners op één taak
- **WHEN** twee hulpverleners zich op dezelfde taak aanmelden
- **THEN** ziet zowel de coordinator als iedere hulpverlener beide namen bij de taak

### Requirement: Overboeking
Als na synchronisatie meer hulpverleners op een taak zijn aangemeld dan het maximum, SHALL iedereen aangemeld blijven en SHALL de taak als overboekt gemarkeerd worden voor de coordinator en de aangemelde hulpverleners.

#### Scenario: Offline gelijktijdig aangemeld
- **WHEN** op een taak met maximum 3 twee groepen los van elkaar in totaal 4 aanmeldingen doen en daarna synchroniseren
- **THEN** blijven alle 4 aangemeld en toont de taak "4/3 – overboekt"

### Requirement: WIP-limiet
Een hulpverlener SHALL op maximaal 2 taken tegelijk zijn aangemeld. Bij 2 lopende taken SHALL hij geen taken meer te zien krijgen die hij kan oppakken, totdat hij een taak afrondt of zich afmeldt.

#### Scenario: Derde taak oppakken
- **WHEN** een hulpverlener met 2 lopende taken de takenlijst opent
- **THEN** ziet hij zijn 2 taken met de opties afronden of afmelden en geen taken om op te pakken

#### Scenario: Andere taak openen bij volle WIP
- **WHEN** een hulpverlener met 2 lopende taken via de kaart of een huis een andere open taak opent
- **THEN** is de knop "Aanmelden" zichtbaar maar uitgeschakeld, met de melding dat het maximum aantal taken al is toegewezen

### Requirement: Zien waar anderen mee bezig zijn
De takenlijst van een hulpverlener SHALL onderscheid maken tussen taken die hij kan oppakken ("Kun je oppakken") en lopende taken die vol zijn omdat anderen eraan werken ("Anderen zijn bezig"). Die laatste SHALL grijs getoond worden met de namen van de hulpverleners die eraan werken, ook als de hulpverlener zelf zijn WIP-limiet bereikt heeft, zodat hij weet waar anderen mee bezig zijn.

#### Scenario: Volle taak van een ander
- **WHEN** een taak met maximaal 2 hulpverleners door Jan en Kees is opgepakt en Piet de takenlijst opent
- **THEN** staat de taak onder "Anderen zijn bezig" met "Bezig: Jan, Kees" en kan Piet zich er niet voor aanmelden

### Requirement: Toewijzing door coordinator
Een beheerder SHALL een taak aan een hulpverlener kunnen toewijzen, ook als die daarmee boven de WIP-limiet komt. De hulpverlener SHALL dan gevraagd worden een taak terug te geven of de overschrijding te accepteren.

#### Scenario: Toewijzing boven de limiet
- **WHEN** de coordinator een taak toewijst aan een hulpverlener met al 2 lopende taken
- **THEN** krijgt de hulpverlener bij synchronisatie een melding en kiest hij een taak om terug te geven of accepteert hij 3 taken

### Requirement: Taakupdates
Aangemelde hulpverleners en beheerders SHALL updateberichten aan een taak kunnen toevoegen, eventueel met foto. Updates SHALL in tijdsvolgorde met auteur getoond worden.

#### Scenario: Voortgang graafwerk
- **WHEN** een hulpverlener bij de graaftaak de update "Nodig: water en een koevoet" plaatst
- **THEN** ziet de coordinator die update na synchronisatie bij de taak

### Requirement: Statusupdate opvragen
Een beheerder SHALL bij een taak een statusupdate kunnen opvragen van de aangemelde hulpverleners. Die SHALL bij ontvangst een notificatie krijgen. De beheerder SHALL per hulpverlener zien of het verzoek nog niet ontvangen, ontvangen of beantwoord is.

#### Scenario: Verzoek bereikt hulpverlener later
- **WHEN** de coordinator een statusupdate opvraagt en een hulpverlener pas een half uur later synchroniseert
- **THEN** krijgt die hulpverlener dan een notificatie en ziet de coordinator na volgende synchronisatie dat het verzoek ontvangen is

### Requirement: Taak afronden
Een aangemelde hulpverlener of beheerder SHALL een taak kunnen afronden met een optionele afsluitende opmerking.

#### Scenario: Status opgenomen
- **WHEN** een hulpverlener na een bezoek de huisstatus bijwerkt en de taak "status opnemen" afrondt
- **THEN** krijgt de taak status afgerond en telt hij niet meer mee voor zijn WIP-limiet

### Requirement: Soorten taken
Er SHALL drie soorten taken zijn: "status opnemen" voor een adres (automatisch aangemaakt zodra er een bewoner zonder contact woont), behoefte (bij elke behoefte van een persoon) en communitytaak (door een beheerder aangemaakt met titel, omschrijving en optioneel een locatie).

#### Scenario: Nieuw adres zonder contact
- **WHEN** er een persoon wordt ingevoerd op een adres waar nog niemand woonde
- **THEN** ontstaat er automatisch één taak "status opnemen" voor dat adres

#### Scenario: Behoefte wordt taak
- **WHEN** een hulpverlener bij Ria de behoefte "onderdak" vastlegt
- **THEN** verschijnt er een taak voor Ria, met haar verblijfplaats of woonadres als locatie, in het overzicht van de coordinator

#### Scenario: Coordinator maakt communitytaak
- **WHEN** een beheerder een communitytaak "Water en gereedschap naar graafploeg" aanmaakt
- **THEN** is die taak na synchronisatie voor hulpverleners zichtbaar

#### Scenario: Standaardomschrijving bij status opnemen
- **WHEN** er automatisch een taak "status opnemen" ontstaat bij een adres
- **THEN** heeft die taak een standaardomschrijving die uitlegt dat de hulpverlener per bewoner contact, gezondheid, verblijf en behoeften vastlegt en de veiligheid van het pand

### Requirement: Status opnemen automatisch afronden
Een taak "status opnemen" SHALL automatisch afgerond worden zodra iedere bewoner van het adres een contact heeft dat na het ontstaan van de taak is vastgelegd. Krijgt het adres later een nieuwe bewoner zonder contact, dan SHALL de taak weer openen.

#### Scenario: Laatste bewoner gesproken
- **WHEN** Piet al gesproken is en een hulpverlener nu contact met Ria vastlegt
- **THEN** is de taak "status opnemen" voor Kerkstraat 4 afgerond en telt hij niet meer mee voor de WIP-limiet

#### Scenario: Nieuwe bewoner erbij
- **WHEN** na het afronden Tom aan Kerkstraat 4 wordt toegevoegd
- **THEN** staat de taak "status opnemen" voor Kerkstraat 4 weer open
