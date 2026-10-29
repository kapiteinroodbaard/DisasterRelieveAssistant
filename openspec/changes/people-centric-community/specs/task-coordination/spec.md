# Spec Delta

## ADDED Requirements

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

## REMOVED Requirements

### Requirement: Taakbronnen
**Reason**: "Status opnemen" hoort bij een adres en hulpvragen worden behoeften van personen.
**Migration**: Zie "Soorten taken" en "Status opnemen automatisch afronden".
