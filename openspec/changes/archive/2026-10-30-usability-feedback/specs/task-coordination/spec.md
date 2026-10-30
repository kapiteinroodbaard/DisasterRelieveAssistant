# Spec Delta

## MODIFIED Requirements

### Requirement: Soorten taken
Er SHALL drie soorten taken zijn: "status opnemen" voor een adres (automatisch aangemaakt zodra er een bewoner zonder contact woont), behoefte (bij elke behoefte van een persoon) en gemeenschapstaak (door een beheerder aangemaakt met titel, omschrijving en optioneel een locatie).

#### Scenario: Nieuw adres zonder contact
- **WHEN** er een persoon wordt ingevoerd op een adres waar nog niemand woonde
- **THEN** ontstaat er automatisch één taak "status opnemen" voor dat adres

#### Scenario: Behoefte wordt taak
- **WHEN** een hulpverlener bij Ria de behoefte "onderdak" vastlegt
- **THEN** verschijnt er een taak voor Ria, met haar verblijfplaats of woonadres als locatie, in het overzicht van de coordinator

#### Scenario: Coordinator maakt communitytaak
- **WHEN** een beheerder een gemeenschapstaak "Water en gereedschap naar graafploeg" aanmaakt
- **THEN** is die taak na synchronisatie voor hulpverleners zichtbaar

#### Scenario: Standaardomschrijving bij status opnemen
- **WHEN** er automatisch een taak "status opnemen" ontstaat bij een adres
- **THEN** heeft die taak een standaardomschrijving die uitlegt dat de hulpverlener per bewoner contact, gezondheid, verblijf en behoeften vastlegt en de veiligheid van het pand, dat hij daarvoor het adres op de kaart aantikt of "Adres openen" kiest om het adresbezoek te openen, en dat de taak zichzelf afrondt zodra er met iedere bewoner contact is geweest

### Requirement: Logboek voor de coordinator
Beheerders SHALL een logboek hebben met de wijzigingen in de gemeenschap, nieuwste eerst: taken (aangemaakt, geprioriteerd, opgepakt, toegewezen, afgemeld, update, afgerond, statusupdate gevraagd), hulpvragen, kaartmarkeringen en kaartpakketten, huiswijzigingen en ledenbeheer. Elke regel SHALL de naam van de auteur en het tijdstip tonen, filterbaar zijn per categorie (taken, kaart, huizen, gemeenschap) en naar het betrokken item leiden. Het logboek SHALL uit het eventlog worden afgeleid en alleen wijzigingen bevatten die de projectie werkelijk doorvoert. Regels van anderen die sinds het vorige bezoek binnenkwamen SHALL als nieuw gemarkeerd worden.

#### Scenario: Hulpverlener neemt een taak op zich
- **WHEN** Pieter zich aanmeldt voor taak "Water halen" en zijn toestel synchroniseert met dat van de coordinator
- **THEN** staat in het logboek van de coordinator "Pieter nam taak op zich: Water halen", gemarkeerd als nieuw

#### Scenario: Markering geplaatst
- **WHEN** Jan een markering "Brand" op de kaart plaatst
- **THEN** staat "Jan plaatste een markering op de kaart: Brand" in het logboek en opent een tik de markering

#### Scenario: Geweigerde wijziging
- **WHEN** een niet-beheerder een gemeenschapstaak probeert aan te maken
- **THEN** verschijnt die niet in het logboek
