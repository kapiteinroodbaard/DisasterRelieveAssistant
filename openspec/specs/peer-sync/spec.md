# peer-sync Specification

## Purpose
Zorgt dat alle communitydata zonder internet en zonder server bij alle leden terechtkomt, via lokaal wifi, Wi-Fi Aware en Bluetooth, ook als toestellen alleen af en toe bij elkaar in de buurt zijn.

## Requirements

### Requirement: Volledige replicatie
Alle communitydata (leden, huizen, personen, taken, updates, markeringen, foto's, locaties, weer en kaartpakketten) SHALL naar alle verbonden leden gesynchroniseerd worden. Na een synchronisatie SHALL beide toestellen dezelfde communitydata hebben.

#### Scenario: Twee toestellen met verschillende wijzigingen
- **WHEN** toestel A een nieuwe hulpvraag heeft en toestel B een nieuwe markering, en ze synchroniseren
- **THEN** hebben beide toestellen zowel de hulpvraag als de markering

### Requirement: Doorgeven van andermans data
Een toestel SHALL ook wijzigingen van andere leden doorgeven die het eerder ontvangen heeft, zodat een reizend toestel data tussen locaties meeneemt.

#### Scenario: Fietser tussen twee locaties
- **WHEN** een hulpverlener bij het coordinatiecentrum synchroniseert, naar een andere locatie fietst en daar met een ander toestel synchroniseert
- **THEN** heeft dat andere toestel de wijzigingen van het coordinatiecentrum, en brengt de fietser bij terugkeer de wijzigingen van die locatie mee

### Requirement: Werken zonder netwerkverbinding
Alle functies SHALL zonder synchronisatie bruikbaar zijn; wijzigingen SHALL lokaal bewaard en bij de eerstvolgende synchronisatie gedeeld worden.

#### Scenario: Status bijwerken zonder verbinding
- **WHEN** een hulpverlener zonder enige verbinding een huisstatus bijwerkt
- **THEN** wordt de wijziging direct lokaal getoond en later gesynchroniseerd

### Requirement: Synchronisatie via lokaal wifi-netwerk
Toestellen op hetzelfde wifi-netwerk SHALL elkaar automatisch vinden en synchroniseren, ook zonder internetverbinding op dat netwerk. Als automatisch vinden niet werkt SHALL een toestel handmatig verbinden via een QR-code met zijn netwerkadres.

#### Scenario: Router op de gemeenschapslocatie zonder internet
- **WHEN** meerdere leden verbonden zijn met de wifi van de gemeenschapslocatie die geen internet heeft
- **THEN** synchroniseren hun toestellen met elkaar

#### Scenario: Router blokkeert automatisch vinden
- **WHEN** toestellen op hetzelfde wifi-netwerk elkaar niet automatisch vinden
- **THEN** kan een gebruiker de netwerk-QR-code van een ander toestel scannen om alsnog te synchroniseren

### Requirement: Synchronisatie zonder wifi-netwerk
Toestellen zonder gemeenschappelijk wifi-netwerk SHALL elkaar in de nabijheid vinden en synchroniseren via Wi-Fi Aware wanneer beide dit ondersteunen, en anders via Bluetooth. Zolang twee toestellen bij elkaar in de buurt zijn SHALL de app blijven proberen te synchroniseren, zonder dat de gebruiker de inzet opnieuw hoeft te starten. Over Wi-Fi Aware SHALL steeds één van beide toestellen de verbinding starten, zodat ze elkaar niet tegelijk proberen te bereiken. Een peer die herhaaldelijk niet bereikbaar is SHALL de synchronisatie met andere toestellen niet onderbreken.

#### Scenario: Twee hulpverleners op straat
- **WHEN** twee hulpverleners zonder wifi-netwerk bij elkaar in de buurt zijn
- **THEN** synchroniseren hun toestellen via Wi-Fi Aware of Bluetooth

#### Scenario: Toestel zonder Wi-Fi Aware
- **WHEN** een van beide toestellen geen Wi-Fi Aware ondersteunt
- **THEN** synchroniseren ze via Bluetooth

#### Scenario: Langer bij elkaar
- **WHEN** twee toestellen met Wi-Fi Aware en zonder gemeenschappelijk wifi-netwerk een half uur bij elkaar liggen en op één ervan een wijziging wordt gemaakt
- **THEN** komt die wijziging binnen enkele minuten op het andere toestel aan, zonder dat de inzet opnieuw is gestart

#### Scenario: Eerste poging na ontdekken
- **WHEN** twee toestellen elkaar via Wi-Fi Aware ontdekken
- **THEN** start alleen één van beide een verbinding en slaagt in de regel de eerste of tweede poging

#### Scenario: Onbereikbare peer in de buurt
- **WHEN** een toestel synchroniseert met peer A terwijl verbindingen met peer B steeds mislukken
- **THEN** wordt de verbinding met peer A niet afgebroken en herstelt het toestel zich hooguit eens per vijf minuten

#### Scenario: Antwoorden komen niet aan
- **WHEN** het antwoord van een toestel op verbindingsverzoeken herhaaldelijk niet verzonden kan worden
- **THEN** herstelt dat toestel zich zelf, zonder dat de andere kant of de gebruiker iets hoeft te doen

### Requirement: Transportvoorkeur
Als meerdere verbindingswegen naar een peer beschikbaar zijn SHALL de app de snelste gebruiken in de volgorde: lokaal wifi-netwerk, Wi-Fi Aware, Bluetooth.

#### Scenario: Peer bereikbaar via wifi en Bluetooth
- **WHEN** een peer zowel via het wifi-netwerk als via Bluetooth bereikbaar is
- **THEN** verloopt de synchronisatie via het wifi-netwerk

### Requirement: Begrensd aantal verbindingen
Een toestel SHALL zelf niet meer peers opzoeken en geen nieuwe uitgaande verbindingen opzetten zodra het een maximum aantal open verbindingen heeft. Het SHALL de peers waarmee het synchroniseert afwisselen, zodat data zich toch over alle peers verspreidt.

#### Scenario: Dertig toestellen in één gebouw
- **WHEN** 30 toestellen op hetzelfde netwerk zijn
- **THEN** zet geen toestel uitgaande verbindingen op boven het maximum en heeft na enkele synchronisatierondes ieder toestel alle data

### Requirement: Inkomende verbindingen boven het maximum
Andere toestellen SHALL via alle transportwegen verbinding met een toestel kunnen maken, ook als dat toestel zijn maximum aantal open verbindingen al bereikt heeft. Het maximum SHALL alleen het zelf zoeken en verbinden begrenzen, niet het accepteren van inkomende verbindingen.

#### Scenario: Toestel op het maximum krijgt inkomende verbinding
- **WHEN** een toestel het maximum aantal open verbindingen heeft en een ander toestel er verbinding mee maakt
- **THEN** accepteert het toestel de verbinding en synchroniseren ze

#### Scenario: Toestel op het maximum zoekt niet verder
- **WHEN** een toestel het maximum aantal open verbindingen heeft
- **THEN** zoekt het niet naar nieuwe peers en zet het zelf geen nieuwe verbindingen op totdat een verbinding gesloten is

### Requirement: Prioriteit van overdracht
Per verbinding SHALL data in volgorde van belang worden overgedragen: eerst communitywijzigingen (statussen, taken, updates, markeringen), dan foto's, dan kaartpakketten. Nieuwe wijzigingen SHALL voorrang krijgen boven een lopende overdracht van foto's of kaartpakketten.

#### Scenario: Nieuwe hulpvraag tijdens kaartoverdracht
- **WHEN** een kaartpakket via Bluetooth wordt overgedragen en er een nieuwe hulpvraag ontstaat
- **THEN** wordt de hulpvraag overgedragen voordat de kaartoverdracht verder gaat

### Requirement: Hervatbare overdracht van grote bestanden
Foto's en kaartpakketten SHALL in delen overgedragen worden. Een onderbroken overdracht SHALL bij een volgende verbinding verdergaan waar ze gebleven was, en delen SHALL van verschillende peers mogen komen.

#### Scenario: Verbinding valt weg tijdens overdracht
- **WHEN** de verbinding wegvalt nadat 60% van een kaartpakket is ontvangen
- **THEN** gaat de overdracht bij de volgende verbinding, met dezelfde of een andere peer, verder vanaf de ontbrekende delen

### Requirement: Controle van Bluetooth, wifi, locatie en achtergrondgebruik
Bij het openen van de app SHALL de app controleren of Bluetooth, wifi en de locatieservice aanstaan en of de app locatietoestemming heeft, of het toestel een herkenbare instelling heeft die Bluetooth of wifi na een aantal minuten automatisch uitzet, en of de app op de achtergrond mag blijven draaien (geen batterijoptimalisatie, geen achtergrondbeperking). Bij een probleem SHALL de app een melding tonen met per probleem een knop naar de juiste instelling.

#### Scenario: Bluetooth staat uit
- **WHEN** een gebruiker de app opent terwijl Bluetooth uitstaat
- **THEN** toont de app een melding dat Bluetooth aan moet voor synchronisatie, met een knop om het aan te zetten

#### Scenario: Batterijoptimalisatie staat aan
- **WHEN** een gebruiker de app opent terwijl batterijoptimalisatie voor de app aanstaat
- **THEN** toont de app een melding dat synchronisatie op de achtergrond kan stoppen, met een knop om de app vrij te stellen

#### Scenario: Locatie staat uit
- **WHEN** een gebruiker de app opent terwijl de locatieservice van het toestel uitstaat
- **THEN** toont de app een melding dat de positie niet gedeeld wordt, met een knop naar de locatie-instellingen; zet de gebruiker locatie aan tijdens een inzet, dan begint het delen vanzelf

#### Scenario: Bluetooth gaat automatisch uit
- **WHEN** het toestel ingesteld is om Bluetooth na een aantal minuten automatisch uit te zetten
- **THEN** toont de app een melding om die optie uit te zetten

### Requirement: Inzet stoppen en weer starten
Een gebruiker SHALL de inzet kunnen stoppen en weer starten. Na stoppen SHALL het toestel niet zoeken, geen verbindingen opzetten of accepteren en lopende sessies afbreken; lokale invoer SHALL blijven werken en na het starten verstuurd worden. Er is geen aparte functie om alleen synchronisatie te pauzeren: zonder synchronisatie bereiken locatie en verzoeken niemand, dus dat is in de praktijk gelijk aan stoppen.

#### Scenario: Stoppen en weer starten
- **WHEN** een gebruiker de inzet stopt, een huis toevoegt en de inzet weer start
- **THEN** wisselt het toestel na het stoppen niets uit en verstuurt het het huis na het starten

### Requirement: Synchronisatiestatus zichtbaar
De app SHALL tonen wanneer en met wie het toestel laatst synchroniseerde en of er een overdracht loopt.

#### Scenario: Gebruiker controleert synchronisatie
- **WHEN** een gebruiker de synchronisatiestatus opent
- **THEN** ziet hij het tijdstip van de laatste synchronisatie, met welke peers en de voortgang van lopende overdrachten
