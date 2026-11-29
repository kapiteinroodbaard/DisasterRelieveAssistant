## MODIFIED Requirements

### Requirement: Startscherm Nu
De app SHALL een eerste tabblad "Nu" hebben dat bij het openen getoond wordt. Het SHALL bovenaan een klein weerkaartje tonen (zie weather-info), daaronder lokale weerswaarschuwingen, daaronder de lopende taken van de gebruiker met per taak een knop "Klaar" en daaronder de eigen status. De knoppen "Ik ben in orde" en "Meer doorgeven" bij de eigen status SHALL alleen zichtbaar zijn als de eigen melding verouderd is of als de gebruiker de statuskaart zelf uitklapt, en SHALL na antwoorden weer inklappen. Heeft de coordinator verzoeken die op een prioriteit wachten, dan SHALL "Nu" dat aantal tonen met een knop naar het overzicht. Is de gebruiker de enige coordinator, dan SHALL "Nu" een melding "Je bent de enige coordinator" tonen die naar Hulpverleners leidt; hulpverleners die geen coordinator zijn SHALL die melding niet zien.

#### Scenario: Hulpverlener met een taak opent de app
- **WHEN** een hulpverlener met de lopende taak "Water halen" de app opent
- **THEN** ziet hij op "Nu" de taak "Water halen" met een knop "Klaar", zonder eerst een ander tabblad te kiezen

#### Scenario: Weerswaarschuwing
- **WHEN** er een lokale oranje waarschuwing voor storm geldt
- **THEN** staat die bovenaan "Nu" onder het weerkaartje en opent een tik het weerscherm

#### Scenario: Niets te doen
- **WHEN** de gebruiker geen lopende taken heeft en zijn status recent is
- **THEN** toont "Nu" "Je hebt geen taak" zonder knop naar de taken, en de eigen status ingeklapt zonder grote knoppen

#### Scenario: Status gevraagd
- **WHEN** de eigen melding ouder is dan de termijn
- **THEN** toont de statuskaart "Ik ben in orde" en "Meer doorgeven", en na "Ik ben in orde" klapt de kaart weer in

#### Scenario: Enige coordinator
- **WHEN** Anna de enige coordinator is en "Nu" opent
- **THEN** ziet zij de melding "Je bent de enige coordinator", en opent een tik het scherm Hulpverleners

#### Scenario: Tweede coordinator aangesteld
- **WHEN** Anna Wim coordinator maakt
- **THEN** verdwijnt de melding bij Anna, en ziet Wim hem ook niet

#### Scenario: Hulpverlener ziet de melding niet
- **WHEN** een hulpverlener die geen coordinator is "Nu" opent in een gemeenschap met één coordinator
- **THEN** ziet hij geen melding over coordinatoren

### Requirement: Eenduidige woorden
De app SHALL voor elk begrip één woord gebruiken volgens een vaste woordenlijst, in alle schermen, meldingen en de helptekst. Het SHALL "gemeenschap" zijn (niet "community") en "coordinator" (niet "beheerder"). Technische termen (sync, peer, inzet, uitgaand/inkomend) SHALL buiten het synchronisatiescherm niet voorkomen. De bovenbalk van het hoofdscherm SHALL alleen de naam van de gemeenschap tonen, zonder synchronisatiestatus of synchronisatieknop.

#### Scenario: Bovenbalk
- **WHEN** een lid de app opent terwijl de telefoon naar andere telefoons zoekt
- **THEN** staat in de bovenbalk alleen de naam van de gemeenschap, zonder "Zoekt telefoons in de buurt…" en zonder sync-icoon

## ADDED Requirements

### Requirement: Zichtbaar meteen opslaan
Op het taak- en persoonsscherm SHALL elke wijziging meteen opgeslagen worden, zonder opslaanknop. Onder de titelbalk SHALL een vaste regel staan "Alles wordt meteen opgeslagen", die na een wijziging op dat scherm "Opgeslagen om <tijd>" toont. Invoer die niet meteen opgeslagen wordt (een getypt taakbericht) SHALL bij het verlaten van het scherm niet stil verloren gaan: de app SHALL vragen of het geplaatst of weggegooid moet worden.

#### Scenario: Gezondheid gewijzigd
- **WHEN** een hulpverlener om 14:32 de gezondheid van Ria op lichtgewond zet
- **THEN** staat onder de titelbalk "Opgeslagen om 14:32", ook nadat de melding onderaan verdwenen is

#### Scenario: Terug met getypt bericht
- **WHEN** een hulpverlener bij een taak "Water nodig" typt en op terug drukt zonder te plaatsen
- **THEN** vraagt de app "Bericht plaatsen?" met "Plaatsen" en "Weggooien"
