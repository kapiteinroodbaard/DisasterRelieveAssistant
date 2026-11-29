# community-identity Specification

## Purpose
Regelt wie bij een community hoort en wat ieder mag: een cryptografische identiteit per gebruiker, het aanmaken van een community, rollen, en toetreden en verwijderen van leden zonder centrale server.

## Requirements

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

#### Scenario: Hulpverlener wijzigt locatie
- **WHEN** een hulpverlener een locatiewijziging probeert te maken
- **THEN** negeren andere toestellen die wijziging

### Requirement: Rollen
De app SHALL twee rollen kennen: beheerder en hulpverlener. Nieuwe leden SHALL de rol hulpverlener krijgen. Alleen beheerders SHALL de rol van een ander lid kunnen wijzigen. Beheerders vervullen de coordinatorfuncties.

#### Scenario: Lid tot beheerder maken
- **WHEN** een beheerder een hulpverlener tot beheerder maakt
- **THEN** heeft dat lid na synchronisatie op alle toestellen de rol beheerder

#### Scenario: Hulpverlener probeert rol te wijzigen
- **WHEN** een hulpverlener probeert de rol van een ander lid te wijzigen
- **THEN** staat de app dat niet toe en negeren andere toestellen zo'n wijziging

#### Scenario: Waarschuwing bij één beheerder
- **WHEN** een community slechts één beheerder heeft
- **THEN** toont de app de beheerder een advies om meer beheerders aan te wijzen

### Requirement: Toetreden via uitnodiging in persoon
Elk lid SHALL een nieuwe gebruiker kunnen toelaten door in persoon diens identiteits-QR-code te scannen en te bevestigen. De toelating SHALL vastleggen wie uitnodigde. Een toelating SHALL geldig zijn als de uitnodiger op dat moment zelf geldig lid was.

#### Scenario: Hulpverlener laat buurman toe
- **WHEN** een hulpverlener de identiteits-QR-code van een nieuwe gebruiker scant en bevestigt
- **THEN** wordt de nieuwe gebruiker lid met rol hulpverlener, ontvangt diens toestel de communitygegevens en zien andere toestellen na synchronisatie wie hem uitnodigde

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
Een beheerder SHALL in de instellingen een gevarenzone hebben waarin hij per categorie (mensen en adressen, taken, kaartpins, kaartpakketten, weerdata, logboek) kan aanvinken welke data voor de hele gemeenschap gewist wordt, na een bevestiging. Het wissen SHALL een ondertekend event zijn dat alleen data verwijdert die vóór dat event ligt; data die daarna wordt toegevoegd SHALL zichtbaar blijven. Leden, rollen en de locatie van de gemeenschap SHALL behouden blijven. Elk toestel SHALL na ontvangst lokale bestanden (foto's, kaartpakketten) opruimen waar niets meer naar verwijst. Wissen door een niet-beheerder SHALL genegeerd worden.

#### Scenario: Na een oefening opnieuw beginnen
- **WHEN** de coordinator na een oefening mensen en adressen, taken en kaartpins wist
- **THEN** zijn die na synchronisatie op alle toestellen verdwenen, blijven kaart, weer en leden bewaard, en staat het wissen in het logboek

#### Scenario: Koppeling vervalt met de persoon
- **WHEN** mensen en adressen gewist worden terwijl Wim aan zijn persoon gekoppeld was
- **THEN** is Wim nog hulpverlener maar niet meer gekoppeld aan een persoon

### Requirement: Hulpverlener koppelen aan een persoon
Een hulpverlener SHALL zichzelf aan een bestaande persoon kunnen koppelen, en een beheerder SHALL elke hulpverlener aan een persoon kunnen koppelen of ontkoppelen. Een persoon SHALL aan hoogstens één hulpverlener gekoppeld zijn. Hulpverleners van buiten de gemeenschap SHALL zonder koppeling volledig kunnen werken.

#### Scenario: Gemeenschapslid wordt hulpverlener
- **WHEN** Wim na het toetreden "Dit ben ik" kiest bij de persoon Wim de Vries
- **THEN** is Wim gekoppeld aan Wim de Vries en kan hij zelf zijn status doorgeven

#### Scenario: Vrijwilliger van buiten
- **WHEN** Sanne uit een andere gemeenschap toetreedt en zich nergens aan koppelt
- **THEN** kan Sanne taken oppakken en mensen bijwerken, en staat zij niet in het overzicht Mensen

### Requirement: Hoofdkwartier
Bij het aanmaken van een community SHALL de app vragen of er een hoofdkwartier is en zo ja de naam en het adres (zoeken, huidige locatie of coördinaten). Een beheerder SHALL het hoofdkwartier later kunnen instellen, wijzigen of weghalen. Het hoofdkwartier SHALL op de kaart met een groot, opvallend eigen icoon en de naam getoond worden. Wijzigingen door een niet-beheerder SHALL genegeerd worden.

#### Scenario: Kerkgebouw als hoofdkwartier
- **WHEN** de coordinator bij het aanmaken "Ja" kiest en "Kerkgebouw De Hoeksteen" op Kerkstraat 1 opgeeft
- **THEN** zien alle leden na synchronisatie het hoofdkwartiericoon met die naam op de kaart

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

### Requirement: Gemeenschap verlaten
Elk lid, ook de enige coordinator, SHALL de gemeenschap kunnen verlaten na een bevestiging die zegt dat alles van dit toestel verdwijnt en dat dit niet ongedaan kan worden gemaakt. Verlaten SHALL alle gegevens van de app op dit toestel wissen (gebeurtenissen, locaties, sleutels en identiteit, foto's, offline kaarten, instellingen) en het delen met anderen stoppen; daarna SHALL de app beginnen bij het eerste scherm. Verlaten SHALL niets aan andere telefoons melden.

#### Scenario: Hulpverlener verlaat de gemeenschap
- **WHEN** Wim in Instellingen "Gemeenschap verlaten" kiest en bevestigt
- **THEN** stopt zijn telefoon met delen, zijn alle gegevens van de app op zijn telefoon weg en toont de app het eerste scherm om een gemeenschap te maken of toe te treden

#### Scenario: Anderen houden hun gegevens
- **WHEN** Wim de gemeenschap verlaten heeft
- **THEN** zien de andere telefoons Wim en alles wat hij eerder gedeeld heeft nog zoals voorheen

#### Scenario: Enige coordinator vertrekt
- **WHEN** de enige coordinator de gemeenschap verlaat
- **THEN** lukt dat zonder extra blokkade, en heeft de gemeenschap daarna geen coordinator meer

#### Scenario: Bevestiging geannuleerd
- **WHEN** de gebruiker in de bevestiging "Annuleren" kiest
- **THEN** blijft alles op het toestel bewaard
