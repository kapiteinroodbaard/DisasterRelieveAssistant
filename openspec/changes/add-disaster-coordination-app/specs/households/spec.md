# Spec Delta

## Purpose

Houdt bij waar leden van de gemeenschap wonen en hoe het met hen gaat: huizen op de kaart met velddienstgroep, veiligheid, contact, hulpvragen en hulpaanbod, en per bewoner de gezondheidstoestand.

## ADDED Requirements

### Requirement: Huis toevoegen
Elk lid SHALL een huis kunnen toevoegen met een locatie op de kaart, een adres, een velddienstgroep (Groep 1, Groep 2, ...) en één of meer bewoners. Bewonersnamen SHALL in één invoerveld ingevoerd kunnen worden. De laatst gekozen velddienstgroep SHALL als standaard worden voorgesteld.

#### Scenario: Snel een huis invoeren
- **WHEN** een lid op de kaart tikt, Groep 3 kiest en "Jansen: Piet, Ria, Tom" invoert
- **THEN** bestaat er een huis in Groep 3 met drie bewoners met achternaam Jansen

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
De coordinator SHALL huizen op de kaart en in lijsten kunnen filteren op velddienstgroep, veiligheidsstatus, gezondheidsstatus en open hulpvragen.

#### Scenario: Filter op groep en status
- **WHEN** de coordinator filtert op Groep 3 en status onbekend
- **THEN** ziet hij alleen huizen in Groep 3 met onbekende status

### Requirement: Mogelijke dubbele huizen
Als twee huizen binnen enkele meters van elkaar in dezelfde velddienstgroep liggen SHALL de coordinator een signaal krijgen en de huizen kunnen samenvoegen, waarbij bewoners, statussen, hulpvragen, foto's en geschiedenis behouden blijven.

#### Scenario: Twee verkenners voeren hetzelfde huis in
- **WHEN** twee hulpverleners offline hetzelfde huis invoeren en daarna synchroniseren
- **THEN** krijgt de coordinator een signaal "mogelijk dubbel" en kan hij de twee samenvoegen tot één huis
