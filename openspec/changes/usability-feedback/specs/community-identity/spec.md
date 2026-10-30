# Spec Delta

## ADDED Requirements

### Requirement: Communitynaam wijzigen
Een beheerder SHALL de naam van de community kunnen wijzigen via een potloodicoon achter de naam bovenaan het hoofdscherm. De nieuwe naam SHALL na synchronisatie bij alle leden getoond worden. Een wijziging door een niet-beheerder SHALL genegeerd worden, en een lege naam SHALL niet opgeslagen worden. Oudere versies van de app SHALL de wijziging overslaan zonder dat de synchronisatie faalt.

#### Scenario: Coordinator hernoemt de community
- **WHEN** een beheerder op het potlood achter "Emmrn Emmerdennen" tikt en de naam wijzigt in "Gemeente Emmen-Noord"
- **THEN** toont het hoofdscherm "Gemeente Emmen-Noord", ook bij andere leden na synchronisatie

#### Scenario: Hulpverlener ziet geen potlood
- **WHEN** een hulpverlener zonder beheerdersrol het hoofdscherm opent
- **THEN** staat er geen potloodicoon achter de communitynaam

#### Scenario: Niet-beheerder wordt genegeerd
- **WHEN** een event met een nieuwe communitynaam binnenkomt van een lid zonder beheerdersrol
- **THEN** blijft de communitynaam ongewijzigd
