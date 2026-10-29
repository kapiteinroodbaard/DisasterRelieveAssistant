# Spec Delta

## MODIFIED Requirements

### Requirement: Data wissen (gevarenzone)
Een beheerder SHALL in de instellingen een gevarenzone hebben waarin hij per categorie (mensen en adressen, taken, kaartpins, kaartpakketten, weerdata, logboek) kan aanvinken welke data voor de hele gemeenschap gewist wordt, na een bevestiging. Het wissen SHALL een ondertekend event zijn dat alleen data verwijdert die vóór dat event ligt; data die daarna wordt toegevoegd SHALL zichtbaar blijven. Leden, rollen en de locatie van de gemeenschap SHALL behouden blijven. Elk toestel SHALL na ontvangst lokale bestanden (foto's, kaartpakketten) opruimen waar niets meer naar verwijst. Wissen door een niet-beheerder SHALL genegeerd worden.

#### Scenario: Na een oefening opnieuw beginnen
- **WHEN** de coordinator na een oefening mensen en adressen, taken en kaartpins wist
- **THEN** zijn die na synchronisatie op alle toestellen verdwenen, blijven kaart, weer en leden bewaard, en staat het wissen in het logboek

#### Scenario: Koppeling vervalt met de persoon
- **WHEN** mensen en adressen gewist worden terwijl Wim aan zijn persoon gekoppeld was
- **THEN** is Wim nog hulpverlener maar niet meer gekoppeld aan een persoon

## ADDED Requirements

### Requirement: Hulpverlener koppelen aan een persoon
Een hulpverlener SHALL zichzelf aan een bestaande persoon kunnen koppelen, en een beheerder SHALL elke hulpverlener aan een persoon kunnen koppelen of ontkoppelen. Een persoon SHALL aan hoogstens één hulpverlener gekoppeld zijn. Hulpverleners van buiten de gemeenschap SHALL zonder koppeling volledig kunnen werken.

#### Scenario: Gemeenschapslid wordt hulpverlener
- **WHEN** Wim na het toetreden "Dit ben ik" kiest bij de persoon Wim de Vries
- **THEN** is Wim gekoppeld aan Wim de Vries en kan hij zelf zijn status doorgeven

#### Scenario: Vrijwilliger van buiten
- **WHEN** Sanne uit een andere gemeenschap toetreedt en zich nergens aan koppelt
- **THEN** kan Sanne taken oppakken en mensen bijwerken, en staat zij niet in het overzicht Mensen
