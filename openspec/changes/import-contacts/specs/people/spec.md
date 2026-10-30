# Spec Delta

## MODIFIED Requirements

### Requirement: Persoon als gemeenschapslid
Elk lid van de app SHALL een persoon kunnen toevoegen met voornaam, familienaam en optioneel een groep (Groep 1, Groep 2, ...), een woonadres en kwetsbaarheden. De groep SHALL bij de persoon horen, niet bij het adres. Een persoon SHALL ook zonder woonadres en zonder groep kunnen bestaan; zonder groep toont de app "Geen groep". Voornaam, familienaam, groep, woonadres en kwetsbaarheden SHALL achteraf te wijzigen zijn. Personen zonder groep SHALL leesbaar blijven voor oudere versies van de app.

#### Scenario: Persoon zonder adres
- **WHEN** een hulpverlener in de opvang iemand aantreft die niet in de app staat en alleen naam en groep invoert
- **THEN** staat die persoon in het overzicht Mensen zonder woonadres en zonder icoon op de kaart

#### Scenario: Gezin met verschillende groepen
- **WHEN** Piet Jansen in Groep 3 staat en zijn inwonende zoon Tom in Groep 5
- **THEN** filtert de coordinator op Groep 5 en ziet hij Tom, maar Piet niet

#### Scenario: Persoon zonder groep
- **WHEN** de coordinator Anna de Vries invoert zonder groep en haar later bewerkt en Groep 2 kiest
- **THEN** staat Anna eerst met "Geen groep" in Mensen en daarna in Groep 2

#### Scenario: Oudere versie leest persoon zonder groep
- **WHEN** een toestel met een oudere 2.x-versie synchroniseert met een toestel waarop Anna zonder groep is ingevoerd
- **THEN** ontvangt en toont het oudere toestel Anna zonder dat de synchronisatie faalt

### Requirement: Snelle invoer van mensen
De invoer SHALL in één reeks kunnen: adres kiezen, familienaam, een voornaamveld per persoon (er verschijnt steeds een nieuw leeg veld), groep of "geen", en "Opslaan en volgende" dat direct een leeg formulier opent. De laatst gekozen groep (of "geen") SHALL als standaard worden voorgesteld. Bij een nieuwe persoon op een bestaand adres SHALL de familienaam van de bewoners voorgevuld zijn.

#### Scenario: Ledenlijst vooraf invoeren
- **WHEN** de coordinator "Kerkstraat 4" kiest, familienaam "Jansen", voornamen "Piet" en "Ria", Groep 3, en op "Opslaan en volgende" tikt
- **THEN** bestaan Piet en Ria Jansen in Groep 3 op Kerkstraat 4 en staat er een leeg formulier klaar met Groep 3 voorgesteld

#### Scenario: Invoer zonder groep
- **WHEN** de coordinator bij de groep "geen" kiest en op "Opslaan en volgende" tikt
- **THEN** bestaan de ingevoerde personen zonder groep en stelt het volgende formulier "geen" voor

### Requirement: Filteren op mensen
Het overzicht SHALL filteren op: contact (nooit, langer dan een te kiezen aantal uren geleden), gezondheid, verblijf (inclusief een specifieke opvangplek), behoefte (categorie), groep (inclusief "Zonder groep"), kwetsbaarheid en hulpverlener (gekoppeld aan een lid). Personen die hulpverlener zijn SHALL in de lijst een zichtbaar label "Hulpverlener" hebben. Filters SHALL te combineren zijn en het aantal treffers SHALL zichtbaar zijn. Een filter SHALL ook op de kaart toegepast kunnen worden.

#### Scenario: Wie heeft niemand gesproken
- **WHEN** de coordinator filtert op Groep 3 en contact langer dan 12 uur geleden of nooit
- **THEN** ziet hij precies de personen in Groep 3 zonder contact in de laatste 12 uur, met het aantal

#### Scenario: Wie zijn hulpverleners
- **WHEN** de coordinator het snelfilter "Hulpverleners" kiest
- **THEN** ziet hij alleen personen die aan een hulpverlener gekoppeld zijn, elk met het label "Hulpverlener"

#### Scenario: Wie zit in de sporthal
- **WHEN** de coordinator filtert op verblijf "Sporthal"
- **THEN** ziet hij alle personen die op die opvangpin verblijven

#### Scenario: Wie heeft nog geen groep
- **WHEN** de coordinator na een import filtert op "Zonder groep"
- **THEN** ziet hij precies de personen zonder groep, met het aantal

## ADDED Requirements

### Requirement: Mensen importeren uit contacten
De coordinator SHALL personen kunnen importeren uit de contacten op zijn toestel; andere leden SHALL die mogelijkheid niet hebben. De app SHALL pas bij het openen van de import om toegang tot de contacten vragen en SHALL per contact alleen voornaam, achternaam en het thuisadres lezen. Eén contact SHALL één persoon worden, zonder groep. Zonder kaartpakket met adresindex op het toestel SHALL de import niet starten en uitleggen dat eerst een kaartpakket nodig is.

#### Scenario: Coordinator importeert
- **WHEN** de coordinator Meer → Mensen importeren kiest, toegang tot de contacten geeft en een kaartpakket heeft
- **THEN** ziet hij een controlelijst met zijn contacten, elk met naam en thuisadres

#### Scenario: Hulpverlener kan niet importeren
- **WHEN** een hulpverlener zonder beheerdersrol het menu Meer opent
- **THEN** ziet hij geen optie Mensen importeren

#### Scenario: Geen kaartpakket
- **WHEN** de coordinator de import opent terwijl er nog geen kaartpakket met adresindex op het toestel staat
- **THEN** start de import niet en legt de app uit dat eerst een kaartpakket gedownload of ontvangen moet worden

#### Scenario: Tussenvoegsel in achternaam
- **WHEN** een contact voornaam "Anna" en achternaam "van der Berg" heeft
- **THEN** wordt de persoon Anna met familienaam "van der Berg"

### Requirement: Adres van een geïmporteerd contact
Het thuisadres van een contact in de vorm "Straat Huisnummer, Plaats" SHALL op dezelfde manier in de offline adresindex worden opgezocht als bij handmatig zoeken, zonder postcode. Een gevonden adres SHALL dezelfde sleutel en positie krijgen als wanneer het met de hand uit de index gekozen was. Per contact SHALL de controlelijst tonen: gevonden, controleren (één treffer maar de plaats wijkt af), niet gevonden (geen of meerdere treffers) of geen thuisadres.

#### Scenario: Adres gevonden
- **WHEN** een contact het thuisadres "Houtweg 122, Assen" heeft en de adresindex precies één Houtweg 122 in Assen bevat
- **THEN** staat het contact op "gevonden" en woont de geïmporteerde persoon op hetzelfde adres als iemand die Houtweg 122 met de hand uit de index koos

#### Scenario: Plaats wijkt af
- **WHEN** een contact "Dorpsstraat 5, Emmen" heeft en de index alleen Dorpsstraat 5 in Klijndijk bevat
- **THEN** staat het contact op "controleren" met het gevonden adres, dat de coordinator moet bevestigen of vervangen

#### Scenario: Huisnummer met toevoeging
- **WHEN** een contact "Kerkstraat 4a, Assen" heeft en de index Kerkstraat 4a in Assen bevat
- **THEN** staat het contact op "gevonden" met Kerkstraat 4a, niet Kerkstraat 4

#### Scenario: Huisgenoten op één adres
- **WHEN** de contacten Piet Jansen en Ria Jansen allebei "Houtweg 122, Assen" hebben
- **THEN** wonen beide geïmporteerde personen op één adres met één icoon op de kaart

### Requirement: Controlelijst bij importeren
Vóór het opslaan SHALL de coordinator een controlelijst zien. Een contact dat niet gevonden is, geen thuisadres heeft of gecontroleerd moet worden SHALL pas geïmporteerd worden nadat de coordinator een adres uit de index kiest, een punt op de kaart prikt of het gevonden adres bevestigt; anders vinkt hij het uit. "Importeer gereed (N)" SHALL alleen de aangevinkte regels opslaan die klaar zijn; de overige blijven in de lijst staan.

#### Scenario: Niet gevonden adres oplossen
- **WHEN** "Nieuweweg 9, Assen" niet in de index staat en de coordinator het punt op de kaart prikt
- **THEN** wordt de regel gereed en wordt de persoon met het geprikte adres geïmporteerd

#### Scenario: Gedeeltelijk importeren
- **WHEN** van 200 contacten er 180 gereed zijn en de coordinator op "Importeer gereed (180)" tikt
- **THEN** bestaan die 180 personen in Mensen en staan de 20 andere nog in de controlelijst

#### Scenario: Contact uitvinken
- **WHEN** de coordinator een contact uitvinkt
- **THEN** wordt dat contact niet geïmporteerd, ook niet als het adres gevonden is

### Requirement: Herhaald importeren
De import SHALL veilig te herhalen zijn: een contact SHALL als "staat al in Mensen" worden overgeslagen wanneer een persoon met dezelfde voornaam en achternaam (zonder op hoofdletters en accenten te letten) al op hetzelfde adres woont. Een adres dat de coordinator voor een contactadres met de hand koos of prikte SHALL op zijn toestel onthouden worden en bij een volgende import voor hetzelfde contactadres automatisch gebruikt worden.

#### Scenario: Import opnieuw na nieuwe leden
- **WHEN** de coordinator na een eerdere import twee nieuwe contacten toevoegt en opnieuw importeert
- **THEN** staan alleen de twee nieuwe contacten klaar en zijn de eerder geïmporteerde overgeslagen

#### Scenario: Geprikt adres onthouden
- **WHEN** de coordinator voor "Nieuweweg 9, Assen" een punt prikte en later een contact met hetzelfde thuisadres importeert
- **THEN** krijgt dat contact automatisch hetzelfde geprikte adres en staat het op "gevonden"
