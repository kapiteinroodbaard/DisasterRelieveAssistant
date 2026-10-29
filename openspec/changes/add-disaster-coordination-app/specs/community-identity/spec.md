# Spec Delta

## Purpose

Regelt wie bij een community hoort en wat ieder mag: een cryptografische identiteit per gebruiker, het aanmaken van een community, rollen, en toetreden en verwijderen van leden zonder centrale server.

## ADDED Requirements

### Requirement: Cryptografische identiteit
Bij de eerste start SHALL de app op het toestel een unieke cryptografische identiteit (sleutelpaar) aanmaken met een door de gebruiker gekozen weergavenaam. De privésleutel MUST het toestel nooit verlaten. Elke wijziging die de gebruiker maakt SHALL met deze identiteit ondertekend worden.

#### Scenario: Eerste start
- **WHEN** een gebruiker de app voor het eerst opent en een naam invult
- **THEN** maakt de app een nieuwe identiteit aan en toont de gebruiker zijn eigen identiteits-QR-code

#### Scenario: Vervalste wijziging
- **WHEN** een toestel een wijziging ontvangt waarvan de handtekening niet klopt met de vermelde auteur
- **THEN** verwerpt het toestel die wijziging

### Requirement: Community aanmaken
Een gebruiker zonder community SHALL een nieuwe community kunnen aanmaken met een naam. De aanmaker SHALL automatisch de rol beheerder krijgen.

#### Scenario: Nieuwe community
- **WHEN** een gebruiker een community "Gemeenschap Stadje" aanmaakt
- **THEN** bestaat de community met die gebruiker als enige lid en beheerder

### Requirement: Locatie van de gemeenschap
Bij het aanmaken van een community SHALL de app om de locatie van de gemeenschap vragen (plaats zoeken met internet, de huidige locatie of coördinaten) met een straal voor het kaartgebied. Die locatie SHALL meteen gebruikt worden om het kaartpakket van dat gebied en het weerbericht op te halen, en SHALL daarna als plek voor het weerbericht dienen. Alleen beheerders SHALL de locatie later kunnen wijzigen.

#### Scenario: Community aanmaken met locatie
- **WHEN** een gebruiker met internet een community aanmaakt en "Woerden" als locatie kiest met straal 3 km
- **THEN** start de app meteen de download van het kaartpakket rond Woerden en haalt hij het weerbericht voor Woerden op

#### Scenario: Reddingswerker wijzigt locatie
- **WHEN** een reddingswerker een locatiewijziging probeert te maken
- **THEN** negeren andere toestellen die wijziging

### Requirement: Rollen
De app SHALL twee rollen kennen: beheerder en reddingswerker. Nieuwe leden SHALL de rol reddingswerker krijgen. Alleen beheerders SHALL de rol van een ander lid kunnen wijzigen. Beheerders vervullen de coordinatorfuncties.

#### Scenario: Lid tot beheerder maken
- **WHEN** een beheerder een reddingswerker tot beheerder maakt
- **THEN** heeft dat lid na synchronisatie op alle toestellen de rol beheerder

#### Scenario: Reddingswerker probeert rol te wijzigen
- **WHEN** een reddingswerker probeert de rol van een ander lid te wijzigen
- **THEN** staat de app dat niet toe en negeren andere toestellen zo'n wijziging

#### Scenario: Waarschuwing bij één beheerder
- **WHEN** een community slechts één beheerder heeft
- **THEN** toont de app de beheerder een advies om meer beheerders aan te wijzen

### Requirement: Toetreden via uitnodiging in persoon
Elk lid SHALL een nieuwe gebruiker kunnen toelaten door in persoon diens identiteits-QR-code te scannen en te bevestigen. De toelating SHALL vastleggen wie uitnodigde. Een toelating SHALL geldig zijn als de uitnodiger op dat moment zelf geldig lid was.

#### Scenario: Reddingswerker laat buurman toe
- **WHEN** een reddingswerker de identiteits-QR-code van een nieuwe gebruiker scant en bevestigt
- **THEN** wordt de nieuwe gebruiker lid met rol reddingswerker, ontvangt diens toestel de communitygegevens en zien andere toestellen na synchronisatie wie hem uitnodigde

#### Scenario: Toelating bereikt ander deel van het netwerk
- **WHEN** een toestel wijzigingen van een nieuw lid ontvangt van een peer
- **THEN** ontvangt het in dezelfde synchronisatie ook de toelating en accepteert het de wijzigingen

### Requirement: Geen communitydata zonder lidmaatschap
Een toestel dat geen lid is van de community MUST geen communitydata ontvangen. Communitydata SHALL versleuteld op het toestel worden opgeslagen.

#### Scenario: Onbekend toestel in de buurt
- **WHEN** een toestel zonder lidmaatschap verbinding probeert te maken voor synchronisatie
- **THEN** wordt geen communitydata uitgewisseld

### Requirement: Overzicht nieuwe leden
Beheerders SHALL een overzicht hebben van nieuwe leden met naam, tijdstip van toelating en uitnodiger, en per lid de leden die hij heeft uitgenodigd.

#### Scenario: Beheerder bekijkt uitnodigingstak
- **WHEN** een beheerder een lid opent
- **THEN** ziet hij wie dat lid uitnodigde en welke leden dat lid zelf heeft uitgenodigd

### Requirement: Lid intrekken
Een beheerder SHALL een lid kunnen intrekken. Na intrekken SHALL nieuwe wijzigingen van dat lid niet meer geaccepteerd worden; eerdere wijzigingen SHALL zichtbaar blijven en gemarkeerd worden als afkomstig van een ingetrokken lid. Leden die het ingetrokken lid uitnodigde SHALL lid blijven tot een beheerder per persoon anders beslist.

#### Scenario: Ingetrokken lid met genodigden
- **WHEN** een beheerder lid Jan intrekt, die eerder Kees uitnodigde
- **THEN** worden nieuwe wijzigingen van Jan niet meer geaccepteerd, blijft Kees lid en ziet de beheerder Kees in de uitnodigingstak van Jan

### Requirement: Data wissen (gevarenzone)
Een beheerder SHALL in de instellingen een gevarenzone hebben waarin hij per categorie (huizen en bewoners, taken, kaartpins, kaartpakketten, weerdata, logboek) kan aanvinken welke data voor de hele gemeenschap gewist wordt, na een bevestiging. Het wissen SHALL een ondertekend event zijn dat alleen data verwijdert die vóór dat event ligt; data die daarna wordt toegevoegd SHALL zichtbaar blijven. Leden, rollen en de locatie van de gemeenschap SHALL behouden blijven. Elk toestel SHALL na ontvangst lokale bestanden (foto's, kaartpakketten) opruimen waar niets meer naar verwijst. Wissen door een niet-beheerder SHALL genegeerd worden.

#### Scenario: Na een oefening opnieuw beginnen
- **WHEN** de coordinator na een oefening huizen, taken en kaartpins wist
- **THEN** zijn die na synchronisatie op alle toestellen verdwenen, blijven kaart, weer en leden bewaard, en staat het wissen in het logboek
