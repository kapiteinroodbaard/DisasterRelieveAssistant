## MODIFIED Requirements

### Requirement: Controle van Bluetooth, wifi, locatie en achtergrondgebruik
De app SHALL bij het openen en terwijl hij open is controleren of Bluetooth, wifi en de locatieservice aanstaan en of de app locatietoestemming heeft, of het toestel een herkenbare instelling heeft die Bluetooth of wifi na een aantal minuten automatisch uitzet, en of de app op de achtergrond mag blijven draaien (geen batterijoptimalisatie, geen achtergrondbeperking). Bij een probleem SHALL de app een opvallende statusbalk bovenaan tonen met het aantal problemen, die niet blokkeert en blijft staan tot alles opgelost is. Een tik SHALL een checklist openen met per probleem één korte zin en één knop naar de juiste instelling, het belangrijkste probleem bovenaan.

#### Scenario: Bluetooth staat uit
- **WHEN** een gebruiker de app opent terwijl Bluetooth uitstaat
- **THEN** staat bovenaan "⚠ Delen met telefoons in de buurt werkt niet – 1 ding oplossen", en opent een tik een checklist met "Bluetooth staat uit" en de knop "Bluetooth aanzetten"

#### Scenario: Batterijoptimalisatie staat aan
- **WHEN** een gebruiker de app opent terwijl batterijoptimalisatie voor de app aanstaat
- **THEN** staat het probleem in de statusbalk en de checklist, met een knop om de app vrij te stellen

#### Scenario: Locatie staat uit
- **WHEN** een gebruiker de app opent terwijl de locatieservice van het toestel uitstaat
- **THEN** staat in de checklist dat de positie niet gedeeld wordt, met een knop naar de locatie-instellingen; zet de gebruiker locatie aan tijdens een inzet, dan begint het delen vanzelf

#### Scenario: Bluetooth gaat automatisch uit
- **WHEN** het toestel ingesteld is om Bluetooth na een aantal minuten automatisch uit te zetten
- **THEN** staat in de checklist een melding om die optie uit te zetten

#### Scenario: Probleem opgelost
- **WHEN** de gebruiker Bluetooth aanzet via het snelmenu terwijl de statusbalk zichtbaar is
- **THEN** verdwijnt de statusbalk binnen enkele seconden zonder dat de gebruiker iets hoeft te sluiten

### Requirement: Synchronisatiestatus zichtbaar
De app SHALL tonen wanneer en met wie het toestel laatst gegevens uitwisselde en of er een overdracht loopt. Staat het uitwisselen uit, dan SHALL op elk hoofdscherm een opvallende rode balk staan met de knop "Aanzetten".

#### Scenario: Gebruiker controleert synchronisatie
- **WHEN** een gebruiker de synchronisatiestatus opent
- **THEN** ziet hij het tijdstip van de laatste uitwisseling, met welke telefoons en de voortgang van lopende overdrachten

#### Scenario: Uitwisselen staat uit
- **WHEN** de gebruiker het uitwisselen heeft gestopt en later de app opent
- **THEN** staat bovenaan een rode balk "Delen met anderen staat uit" met de knop "Aanzetten"
