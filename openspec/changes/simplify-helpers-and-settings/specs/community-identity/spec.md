## MODIFIED Requirements

### Requirement: Toetreden via uitnodiging in persoon
Elk lid SHALL een nieuwe gebruiker kunnen toelaten door in persoon diens identiteits-QR-code te scannen en te bevestigen. Toelaten SHALL te starten zijn via Meer → Hulpverleners, via "+ Persoon" op Mensen en via het persoonsscherm van een persoon die nog niet gekoppeld is. Na het scannen SHALL het lid kiezen wie de nieuwe gebruiker is: een persoon uit de lijst (voorstellen op naam, de persoon vanwaar het toelaten startte bovenaan) of "Iemand van buiten de gemeenschap". De toelating SHALL vastleggen wie uitnodigde. Een toelating SHALL geldig zijn als de uitnodiger op dat moment zelf geldig lid was.

#### Scenario: Hulpverlener laat buurman toe
- **WHEN** een hulpverlener de identiteits-QR-code van een nieuwe gebruiker scant en bevestigt
- **THEN** wordt de nieuwe gebruiker lid met rol hulpverlener, ontvangt diens toestel de communitygegevens en zien andere toestellen na synchronisatie wie hem uitnodigde

#### Scenario: Toelating bereikt ander deel van het netwerk
- **WHEN** een toestel wijzigingen van een nieuw lid ontvangt van een peer
- **THEN** ontvangt het in dezelfde synchronisatie ook de toelating en accepteert het de wijzigingen

#### Scenario: Toelaten vanuit Mensen
- **WHEN** een lid op Mensen op "+ Persoon" tikt
- **THEN** kan hij kiezen voor "Iemand toelaten tot de app" en komt hij bij het scannen van de QR-code

#### Scenario: Toelaten vanaf het persoonsscherm
- **WHEN** een lid op het persoonsscherm van Ria Jansen op "Deze persoon helpt mee" tikt en Ria's QR-code scant
- **THEN** staat Ria Jansen bovenaan bij "Wie is dit?" en hoeft het lid haar alleen aan te tikken

### Requirement: Hulpverlener koppelen aan een persoon
Een hulpverlener SHALL zichzelf aan een bestaande persoon kunnen koppelen, en een coordinator SHALL elke hulpverlener aan een persoon kunnen koppelen of ontkoppelen. Koos het toelatende lid een persoon, dan SHALL de nieuwe gebruiker na de eerste synchronisatie één vraag krijgen ("Ben jij Ria Jansen?" met adres en huisgenoten) en SHALL "Ja, dat ben ik" de koppeling vastleggen vanaf zijn eigen toestel. Een persoon SHALL aan hoogstens één hulpverlener gekoppeld zijn. Hulpverleners van buiten de gemeenschap SHALL zonder koppeling volledig kunnen werken.

#### Scenario: Gemeenschapslid wordt hulpverlener
- **WHEN** Wim na het toetreden "Dit ben ik" kiest bij de persoon Wim de Vries
- **THEN** is Wim gekoppeld aan Wim de Vries en kan hij zelf zijn status doorgeven

#### Scenario: Vrijwilliger van buiten
- **WHEN** Sanne uit een andere gemeenschap toetreedt en zich nergens aan koppelt
- **THEN** kan Sanne taken oppakken en mensen bijwerken, en staat zij niet in het overzicht Mensen

#### Scenario: Voorstel van het toelatende lid bevestigen
- **WHEN** het toelatende lid bij "Wie is dit?" Ria Jansen koos en Ria na de eerste synchronisatie op "Ja, dat ben ik" tikt
- **THEN** is Ria gekoppeld aan de persoon Ria Jansen, ook op toestellen met een oudere versie

#### Scenario: Voorstel klopt niet
- **WHEN** Ria op "Nee" tikt bij "Ben jij Ria Jansen?"
- **THEN** is er geen koppeling en ziet Ria de gewone vraag "Wie ben jij?"

### Requirement: Data wissen (gevarenzone)
Een coordinator SHALL op het scherm Gemeenschap een gevarenzone hebben waarin hij per categorie (mensen en adressen, taken, kaartpins, kaartpakketten, weerdata, logboek) kan aanvinken welke data voor de hele gemeenschap gewist wordt, na een bevestiging. Het wissen SHALL een ondertekend event zijn dat alleen data verwijdert die vóór dat event ligt; data die daarna wordt toegevoegd SHALL zichtbaar blijven. Leden, rollen en de locatie van de gemeenschap SHALL behouden blijven. Elk toestel SHALL na ontvangst lokale bestanden (foto's, kaartpakketten) opruimen waar niets meer naar verwijst. Wissen door een niet-coordinator SHALL genegeerd worden.

#### Scenario: Na een oefening opnieuw beginnen
- **WHEN** de coordinator na een oefening mensen en adressen, taken en kaartpins wist
- **THEN** zijn die na synchronisatie op alle toestellen verdwenen, blijven kaart, weer en leden bewaard, en staat het wissen in het logboek

#### Scenario: Koppeling vervalt met de persoon
- **WHEN** mensen en adressen gewist worden terwijl Wim aan zijn persoon gekoppeld was
- **THEN** is Wim nog hulpverlener maar niet meer gekoppeld aan een persoon
