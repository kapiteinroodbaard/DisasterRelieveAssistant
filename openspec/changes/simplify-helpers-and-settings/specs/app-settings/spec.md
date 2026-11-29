## ADDED Requirements

### Requirement: Instellingen per toestel
Het scherm Instellingen SHALL alleen instellingen bevatten die een gebruiker zelf zinvol kiest: de weergave (zoals toestel, licht, donker) en locatie delen aan of gepauzeerd. Het SHALL geen getallen, technische drempels of webadressen tonen. Onderaan SHALL het een gevarenzone hebben met "Gemeenschap verlaten" (zie community-identity "Gemeenschap verlaten"), voor elk lid.

#### Scenario: Hulpverlener opent de instellingen
- **WHEN** een hulpverlener Meer → Instellingen opent
- **THEN** ziet hij de weergavekeuze, de schakelaar voor locatie delen en onderaan de gevarenzone met "Gemeenschap verlaten"

### Requirement: Vaste technische waarden
De app SHALL de volgende waarden vast gebruiken zonder dat een gebruiker ze kan wijzigen: locatie vastleggen elke 60 seconden, locatie grijs na 5 minuten, hoogstens 4 open verbindingen, weerbericht verouderd na 12 uur, "Hoe gaat het met jou?" na 6 uur zonder eigen melding. De adressen van de bronnen (Protomaps-builds, Overpass, Nominatim, Open-Meteo, MeteoAlarm) SHALL vast in de app staan.

#### Scenario: Oude instellingen na een update
- **WHEN** een toestel dat eerder een locatie-interval van 30 seconden had ingesteld de nieuwe versie krijgt
- **THEN** legt het de locatie elke 60 seconden vast en is het oude getal nergens meer te zien

#### Scenario: Kaartpakket downloaden
- **WHEN** een coordinator een kaartpakket downloadt
- **THEN** gebruikt de app de vaste Protomaps- en Overpass-adressen

### Requirement: Scherm Gemeenschap
Een coordinator SHALL via Meer een scherm "Gemeenschap" hebben met de instellingen die voor de hele gemeenschap gelden: naam, locatie van de gemeenschap, hoofdkwartier, weerregio, takenlimiet en de gevarenzone. Voor een hulpverlener die geen coordinator is SHALL dit item niet in Meer staan. Elke instelling SHALL hetzelfde patroon volgen: een kopje, daaronder de huidige waarde en één knop om te wijzigen; kopjes SHALL duidelijk groter zijn dan de waarden en uitleg SHALL als opvallende uitleg (niet als kleine grijze tekst) staan.

#### Scenario: Coordinator wijzigt de takenlimiet
- **WHEN** een coordinator Meer → Gemeenschap opent en de takenlimiet op 3 zet
- **THEN** geldt na synchronisatie bij alle leden een limiet van 3

#### Scenario: Hulpverlener ziet geen Gemeenschap
- **WHEN** een hulpverlener die geen coordinator is Meer opent
- **THEN** staat daar geen item Gemeenschap

#### Scenario: Overzichtelijke opmaak
- **WHEN** een coordinator het scherm Gemeenschap opent
- **THEN** staan naam, locatie, hoofdkwartier, weerswaarschuwingen en taken tegelijk elk als kopje met eronder de waarde en één knop "Wijzigen", en is geen waarde groter dan zijn kopje

