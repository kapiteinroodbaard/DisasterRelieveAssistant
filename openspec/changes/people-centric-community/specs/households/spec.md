# Spec Delta

## MODIFIED Requirements

### Requirement: Statusgeschiedenis
Van elk adres SHALL de geschiedenis zichtbaar zijn van wijzigingen aan het pand en van de bewoners, met tijdstip en auteur.

#### Scenario: Tijdlijn bekijken
- **WHEN** een gebruiker de geschiedenis van een adres opent
- **THEN** ziet hij de wijzigingen aan het pand en aan zijn bewoners in tijdsvolgorde met wie ze maakte

## ADDED Requirements

### Requirement: Adresbezoek voor gebruik onder stress
Het adresscherm SHALL bovenaan tonen om welk adres en welke familie(s) het gaat, in de ernstkleur van het adres, met de bewoondheid en het laatste contact met een van de bewoners. Daaronder SHALL het scherm genummerde stappen tonen: (1) veiligheid van het pand, (2) per bewoner contact, gezondheid en verblijf, (3) behoeften per bewoner, (4) bezoek afronden. Alle keuzes voor veiligheid, gezondheid en verblijf SHALL tegelijk zichtbaar zijn als grote knoppen, waarbij de gekozen optie gevuld is in zijn statuskleur. Kwetsbaarheden van een bewoner SHALL opvallend getoond worden. Foto's van het pand en de tijdlijn SHALL ingeklapt onderaan staan.

#### Scenario: Snel de status van een adres vastleggen
- **WHEN** een hulpverlener bij een adres aankomt en het adresscherm opent
- **THEN** kan hij zonder te scrollen binnen een rij of een menu te openen de veiligheid en per bewoner de gezondheid en het verblijf kiezen en daarna met één knop het bezoek afronden

#### Scenario: Bezoek afronden legt contact vast
- **WHEN** een hulpverlener het bezoek afrondt nadat hij Piet en Ria heeft gezien
- **THEN** hebben Piet en Ria laatste contact zojuist door die hulpverlener, en bewoners voor wie hij "niet aangetroffen" koos niet

### Requirement: Veiligheid van het pand
Elk adres SHALL een veiligheidsstatus van het pand hebben (onbekend, veilig, onveilig). Een nieuw adres SHALL veiligheid onbekend hebben. De veiligheid gaat over het gebouw; "geëvacueerd" is geen pandstatus meer maar volgt uit het verblijf van de bewoners.

#### Scenario: Pand onveilig
- **WHEN** een hulpverlener bij Kerkstraat 4 de veiligheid op onveilig zet
- **THEN** toont het adres pand onveilig en blijven verblijf en gezondheid van de bewoners ongewijzigd

### Requirement: Foto's bij een adres
Bij een adres SHALL foto's van het pand toegevoegd kunnen worden die gesynchroniseerd en op volledig scherm vergroot bekeken kunnen worden.

#### Scenario: Foto van ingestort pand
- **WHEN** een hulpverlener een foto bij een adres toevoegt
- **THEN** kunnen andere leden na synchronisatie de foto bij dat adres zien en vergroten

### Requirement: Adres op de kaart
Een adres SHALL op de kaart verschijnen zodra minstens één persoon er als woonadres naar verwijst, en verdwijnen zodra er niemand meer woont. Het icoon SHALL de bewoondheid tonen, het aantal mensen dat er nu aanwezig is, en een kleur die de ernstigste zorg van de bewoners en het pand weergeeft.

#### Scenario: Adres ontstaat met de eerste bewoner
- **WHEN** voor Tom het woonadres Dorpsweg 12 wordt gekozen en er nog niemand anders woont
- **THEN** verschijnt er een icoon op Dorpsweg 12 zonder dat iemand een pin heeft geplaatst

#### Scenario: Laatste bewoner verhuist
- **WHEN** Tom een ander woonadres krijgt
- **THEN** verdwijnt het icoon op Dorpsweg 12

#### Scenario: Bewoner vermist
- **WHEN** een bewoner van een adres op vermist staat
- **THEN** toont het adresicoon die ernstige status

### Requirement: Adres als eigenschap van een persoon
Een woonadres SHALL gekozen worden uit de offline adresindex, of, als het daar niet in staat, eenmalig op de kaart geprikt worden met een vrij label. Medebewoners SHALL "zelfde adres als" een bestaande persoon kunnen kiezen. Personen die hetzelfde adres uit de index kiezen SHALL automatisch op hetzelfde adres wonen, ook als ze op verschillende toestellen zijn ingevoerd.

#### Scenario: Twee toestellen, hetzelfde adres
- **WHEN** twee hulpverleners offline elk een bewoner invoeren met adres "Kerkstraat 4" uit de adresindex en daarna synchroniseren
- **THEN** is er één adres Kerkstraat 4 met beide bewoners en één icoon op de kaart

#### Scenario: Adres niet in de index
- **WHEN** een boerderij niet in de adresindex staat en de coordinator het punt op de kaart prikt met label "Hoeve De Linde"
- **THEN** kunnen medebewoners via "zelfde adres als" op hetzelfde adres worden gezet

### Requirement: Bewoondheid van een adres
De bewoondheid van een adres SHALL worden afgeleid uit het verblijf van de bewoners: bewoond (minstens één persoon thuis of bij iemand op dit adres), verlaten (van alle bewoners bekend dat ze elders of weg zijn), deels bekend (sommigen thuis of weg, van anderen onbekend) of onbekend (van niemand bekend). Personen die bij een bewoner van dit adres verblijven SHALL meetellen als aanwezig.

#### Scenario: Verlaten woning
- **WHEN** Piet in de sporthal verblijft en Ria bij haar zus
- **THEN** is Kerkstraat 4 verlaten met 0 aanwezigen

#### Scenario: Logeerders
- **WHEN** Piet en Ria thuis zijn en Tom bij Ria verblijft
- **THEN** is Kerkstraat 4 bewoond met 3 aanwezigen

### Requirement: Adrespositie corrigeren
Een lid SHALL de positie of het label van een adres kunnen corrigeren; de correctie SHALL gelden voor alle bewoners van dat adres.

#### Scenario: Pin staat aan de verkeerde kant van de straat
- **WHEN** een hulpverlener de positie van Kerkstraat 4 verplaatst
- **THEN** staat het icoon voor alle bewoners op de nieuwe positie

## REMOVED Requirements

### Requirement: Huisscherm voor gebruik onder stress
**Reason**: Het huisscherm wordt een adresbezoek met per bewoner contact, gezondheid en verblijf.
**Migration**: Zie "Adresbezoek voor gebruik onder stress".

### Requirement: Huisstatus
**Reason**: De veiligheid gaat alleen nog over het pand; contact hoort bij personen en "geëvacueerd" volgt uit hun verblijf.
**Migration**: Zie "Veiligheid van het pand" en capability `people`, "Contact met een persoon".

### Requirement: Foto's bij een huis
**Reason**: Foto's horen bij het adres (het pand).
**Migration**: Zie "Foto's bij een adres".

### Requirement: Huis op de kaart
**Reason**: Huizen worden niet meer gepind; het adresicoon wordt afgeleid uit de bewoners.
**Migration**: Zie "Adres op de kaart" en "Bewoondheid van een adres".

### Requirement: Huis toevoegen
**Reason**: Er worden geen huizen meer los aangemaakt; een adres ontstaat doordat een persoon er woont.
**Migration**: Personen invoeren met een woonadres (capability `people`, "Snelle invoer van mensen"). Bèta-data wordt niet gemigreerd.

### Requirement: Gezondheidsstatus per persoon
**Reason**: Gezondheid hoort bij de persoon zelf.
**Migration**: Zie capability `people`, "Gezondheid per persoon"; bijzonderheden worden kwetsbaarheden.

### Requirement: Hulpvragen en hulpaanbod
**Reason**: Behoeften en hulpaanbod horen bij personen, niet bij een huis.
**Migration**: Zie capability `people`, "Behoeften en hulpaanbod per persoon".

### Requirement: Filteren voor de coordinator
**Reason**: Filteren gebeurt op mensen in het overzicht Mensen, met doorwerking op de kaart.
**Migration**: Zie capability `people`, "Filteren op mensen".

### Requirement: Mogelijke dubbele huizen
**Reason**: Hetzelfde adres uit de adresindex is automatisch hetzelfde adres; samenvoegen van huizen is niet meer nodig.
**Migration**: Dubbel ingevoerde personen verwijdert een beheerder (capability `people`, "Persoon verwijderen").
