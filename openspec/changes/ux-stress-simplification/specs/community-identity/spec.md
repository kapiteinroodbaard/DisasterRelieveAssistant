## MODIFIED Requirements

### Requirement: Community aanmaken
Een gebruiker zonder gemeenschap SHALL een nieuwe gemeenschap kunnen aanmaken met een wizard van één vraag per stap: (1) naam, (2) waar de gemeenschap is, (3) of er een hoofdkwartier is, (4) weerswaarschuwingen, (5) controle en aanmaken. Elke stap SHALL een knop "Volgende" onderaan hebben en een stapaanduiding ("Stap 2 van 5"). Stap 3 en 4 SHALL overgeslagen kunnen worden met "Later". Kan een stap niet verder, dan SHALL de app zeggen wat er ontbreekt. De aanmaker SHALL automatisch de rol coordinator krijgen.

#### Scenario: Nieuwe community
- **WHEN** een gebruiker de wizard doorloopt met naam "Gemeenschap Stadje", een locatie en bij hoofdkwartier en weer "Later" kiest
- **THEN** bestaat de gemeenschap met die gebruiker als enige lid en coordinator, zonder hoofdkwartier en weerregio

#### Scenario: Locatie ontbreekt
- **WHEN** een gebruiker in stap 2 op "Volgende" tikt zonder een locatie te kiezen
- **THEN** blijft hij op stap 2 en ziet hij "Kies eerst waar de gemeenschap is"

#### Scenario: Terug naar een eerdere stap
- **WHEN** een gebruiker in stap 4 op terug tikt
- **THEN** staat hij op stap 3 met zijn eerdere keuze nog ingevuld

### Requirement: Rollen
De app SHALL twee rollen kennen: coordinator en hulpverlener. Nieuwe leden SHALL de rol hulpverlener krijgen. Alleen coordinators SHALL de rol van een ander lid kunnen wijzigen. In de UI SHALL de rol "Coordinator" heten; de opslag en het eventformaat houden de bestaande rolnaam.

#### Scenario: Lid tot beheerder maken
- **WHEN** een coordinator een hulpverlener tot coordinator maakt
- **THEN** heeft dat lid na synchronisatie op alle toestellen de rol coordinator, ook op toestellen met een oudere versie

#### Scenario: Hulpverlener probeert rol te wijzigen
- **WHEN** een hulpverlener probeert de rol van een ander lid te wijzigen
- **THEN** staat de app dat niet toe en negeren andere toestellen zo'n wijziging

#### Scenario: Waarschuwing bij één beheerder
- **WHEN** een gemeenschap slechts één coordinator heeft
- **THEN** toont de app de coordinator een advies om meer coordinators aan te wijzen
