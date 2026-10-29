# households Specification

## Purpose
Houdt bij waar leden van de gemeenschap wonen en hoe het met hen gaat: huizen op de kaart met groep, veiligheid, contact, hulpvragen en hulpaanbod, en per bewoner de gezondheidstoestand.

## Requirements

### Requirement: Huis toevoegen
Elk lid SHALL een huis kunnen toevoegen met een locatie op de kaart, een adres, een groep (Groep 1, Groep 2, ...) en één of meer bewoners. Bewoners SHALL ingevoerd worden met één veld voor de familienaam en een apart veld per voornaam (er verschijnt steeds een nieuw leeg voornaamveld); bij een nieuwe bewoner van een bestaand huis SHALL de familienaam van het huishouden voorgevuld zijn. Voornaam en familienaam SHALL ook achteraf apart te wijzigen zijn. De laatst gekozen groep SHALL als standaard worden voorgesteld.

#### Scenario: Snel een huis invoeren
- **WHEN** een lid op de kaart tikt, Groep 3 kiest, als familienaam "Jansen" en als voornamen "Piet", "Ria" en "Tom" invoert
- **THEN** bestaat er een huis in Groep 3 met drie bewoners met achternaam Jansen

### Requirement: Huisscherm voor gebruik onder stress
Het huisscherm SHALL bovenaan tonen om welke familie, welk adres en welke groep het gaat, in de ernstkleur van het huis, met wanneer en door wie er laatst contact was. Daaronder SHALL het scherm genummerde stappen tonen: (1) veiligheid van het huis, (2) gezondheid per bewoner, (3) hulpvragen, (4) contact vastleggen. Alle keuzes voor veiligheid en gezondheid SHALL tegelijk zichtbaar zijn als grote knoppen, waarbij de gekozen optie gevuld is in zijn statuskleur. Bijzonderheden van een bewoner SHALL opvallend getoond worden. Foto's, hulpaanbod, groep wijzigen en de tijdlijn SHALL ingeklapt onderaan staan.

#### Scenario: Snel de status van een huis vastleggen
- **WHEN** een hulpverlener bij een huis aankomt en het huisscherm opent
- **THEN** kan hij zonder te scrollen binnen een rij of een menu te openen de veiligheid en per bewoner de gezondheid kiezen en daarna met één knop het contact vastleggen

### Requirement: Huisstatus
Elk huis SHALL een veiligheidsstatus hebben (onbekend, geëvacueerd, veilig, onveilig) en een laatste contact (datum, tijd en door wie). Een nieuw huis SHALL de veiligheidsstatus onbekend hebben.

#### Scenario: Status bijwerken na bezoek
- **WHEN** een hulpverlener na een bezoek de veiligheidsstatus op onveilig zet
- **THEN** toont het huis veiligheidsstatus onveilig met het laatste contact op dat moment door die hulpverlener

### Requirement: Gezondheidsstatus per persoon
Elke bewoner SHALL een gezondheidsstatus hebben: onbekend, gezond, lichtgewond, zwaargewond, overleden of vermist. Een bewoner SHALL een vrij tekstveld voor bijzonderheden hebben (bv. rolstoel, insuline).

#### Scenario: Gezin met één gewonde
- **WHEN** een hulpverlener bij een gezin van drie de vader op zwaargewond en de anderen op gezond zet
- **THEN** toont het huis per bewoner de juiste gezondheidsstatus

### Requirement: Hulpvragen en hulpaanbod
Een huis SHALL nul of meer hulpvragen en nul of meer hulpaanbiedingen kunnen hebben, elk als vrij invulbaar tekstveld. Elke hulpvraag SHALL als afzonderlijke taak bij de coordinator binnenkomen.

#### Scenario: Hulpvraag registreren
- **WHEN** een hulpverlener bij een huis de hulpvraag "Water nodig voor 3 personen" toevoegt
- **THEN** verschijnt er een nieuwe taak voor dat huis in het overzicht van de coordinator

#### Scenario: Hulpaanbod registreren
- **WHEN** een hulpverlener bij een huis het hulpaanbod "Onderdak voor 2 personen, heeft aggregaat" invoert
- **THEN** is dat aanbod na synchronisatie bij het huis zichtbaar en ontstaat er geen taak

### Requirement: Foto's bij een huis
Bij een huis SHALL foto's toegevoegd kunnen worden die gesynchroniseerd en op volledig scherm vergroot bekeken kunnen worden.

#### Scenario: Foto van ingestort huis
- **WHEN** een hulpverlener een foto bij een huis toevoegt
- **THEN** kunnen andere leden na synchronisatie de foto bij dat huis zien en vergroten

### Requirement: Huis op de kaart
Huizen SHALL op de kaart worden getoond met een klein huisicoon, in een kleur die de meest ernstige status van het huis en zijn bewoners weergeeft.

#### Scenario: Huis met vermiste bewoner
- **WHEN** een bewoner van een huis op vermist staat
- **THEN** toont het huis-icoon op de kaart die ernstige status

### Requirement: Statusgeschiedenis
Van elk huis en elke bewoner SHALL de geschiedenis van statuswijzigingen zichtbaar zijn met tijdstip en auteur.

#### Scenario: Tijdlijn bekijken
- **WHEN** een gebruiker de geschiedenis van een huis opent
- **THEN** ziet hij alle statuswijzigingen in tijdsvolgorde met wie ze maakte

### Requirement: Filteren voor de coordinator
De coordinator SHALL huizen op de kaart en in lijsten kunnen filteren op groep, veiligheidsstatus, gezondheidsstatus en open hulpvragen.

#### Scenario: Filter op groep en status
- **WHEN** de coordinator filtert op Groep 3 en status onbekend
- **THEN** ziet hij alleen huizen in Groep 3 met onbekende status

### Requirement: Mogelijke dubbele huizen
Als twee huizen binnen enkele meters van elkaar in dezelfde groep liggen SHALL de coordinator een signaal krijgen en de huizen kunnen samenvoegen, waarbij bewoners, statussen, hulpvragen, foto's en geschiedenis behouden blijven.

#### Scenario: Twee verkenners voeren hetzelfde huis in
- **WHEN** twee hulpverleners offline hetzelfde huis invoeren en daarna synchroniseren
- **THEN** krijgt de coordinator een signaal "mogelijk dubbel" en kan hij de twee samenvoegen tot één huis
