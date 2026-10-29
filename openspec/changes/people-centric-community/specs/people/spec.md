# Spec Delta

## Purpose

Houdt per gemeenschapslid bij hoe het met diegene gaat: of er contact is geweest, de gezondheid, waar diegene nu
verblijft en wat diegene nodig heeft, met een overzicht en filters voor de coordinator.

## ADDED Requirements

### Requirement: Persoon als gemeenschapslid
Elk lid van de app SHALL een persoon kunnen toevoegen met voornaam, familienaam, groep (Groep 1, Groep 2, ...) en optioneel een woonadres en kwetsbaarheden. De groep SHALL bij de persoon horen, niet bij het adres. Een persoon SHALL ook zonder woonadres kunnen bestaan. Voornaam, familienaam, groep, woonadres en kwetsbaarheden SHALL achteraf te wijzigen zijn.

#### Scenario: Persoon zonder adres
- **WHEN** een hulpverlener in de opvang iemand aantreft die niet in de app staat en alleen naam en groep invoert
- **THEN** staat die persoon in het overzicht Mensen zonder woonadres en zonder icoon op de kaart

#### Scenario: Gezin met verschillende groepen
- **WHEN** Piet Jansen in Groep 3 staat en zijn inwonende zoon Tom in Groep 5
- **THEN** filtert de coordinator op Groep 5 en ziet hij Tom, maar Piet niet

### Requirement: Snelle invoer van mensen
De invoer SHALL in één reeks kunnen: adres kiezen, familienaam, een voornaamveld per persoon (er verschijnt steeds een nieuw leeg veld), groep, en "Opslaan en volgende" dat direct een leeg formulier opent. De laatst gekozen groep SHALL als standaard worden voorgesteld. Bij een nieuwe persoon op een bestaand adres SHALL de familienaam van de bewoners voorgevuld zijn.

#### Scenario: Ledenlijst vooraf invoeren
- **WHEN** de coordinator "Kerkstraat 4" kiest, familienaam "Jansen", voornamen "Piet" en "Ria", Groep 3, en op "Opslaan en volgende" tikt
- **THEN** bestaan Piet en Ria Jansen in Groep 3 op Kerkstraat 4 en staat er een leeg formulier klaar met Groep 3 voorgesteld

### Requirement: Kwetsbaarheden
Een persoon SHALL nul of meer kwetsbaarheden hebben als korte vrije labels (bijv. rolstoel, insuline, slechthorend). Kwetsbaarheden SHALL opvallend getoond worden bij de persoon en op het adresbezoek.

#### Scenario: Kwetsbaarheid zichtbaar bij bezoek
- **WHEN** Ria de kwetsbaarheid "zuurstof" heeft en een hulpverlener het adres bezoekt
- **THEN** ziet de hulpverlener bij Ria opvallend "zuurstof" staan

### Requirement: Contact met een persoon
Per persoon SHALL contact vastgelegd kunnen worden met tijdstip, wie het vastlegde en hoe: gezien, gebeld, via een ander of zelf doorgegeven. De persoon SHALL het laatste contact tonen; een persoon zonder contact SHALL als "nog geen contact" getoond worden.

#### Scenario: Via de buurvrouw
- **WHEN** een hulpverlener hoort van de buurvrouw dat Tom bij zijn zus is en contact "via een ander" vastlegt
- **THEN** toont Tom laatste contact zojuist door die hulpverlener, via een ander

### Requirement: Gezondheid per persoon
Elke persoon SHALL een gezondheidsstatus hebben: onbekend, gezond, lichtgewond, zwaargewond, overleden of vermist. Een nieuwe persoon SHALL gezondheid onbekend hebben. Een gezondheidswijziging SHALL ook als contact gelden, tenzij de hulpverlener aangeeft dat het via een ander is.

#### Scenario: Gezondheid zetten bij bezoek
- **WHEN** een hulpverlener Piet op zwaargewond zet
- **THEN** toont Piet zwaargewond en laatste contact zojuist door die hulpverlener

### Requirement: Verblijfplaats van een persoon
Elke persoon SHALL een verblijfplaats hebben: thuis, op een opvang-, verzamel- of EHBO-pin, bij een ander gemeenschapslid, op een ander adres, weg en onbekend waar, of onbekend. Bij elke keuze SHALL een vrije toelichting mogelijk zijn ("bij zus in Utrecht"). Een nieuwe persoon SHALL verblijf onbekend hebben.

#### Scenario: Bij een ander gemeenschapslid
- **WHEN** een hulpverlener vastlegt dat Tom verblijft bij Ria Jansen
- **THEN** toont Tom verblijf "bij Ria Jansen" en telt hij mee als aanwezig op het woonadres van Ria

#### Scenario: Lege woning aangetroffen
- **WHEN** een hulpverlener bij een adres niemand aantreft en voor de bewoners "weg, onbekend waar" kiest
- **THEN** tonen die bewoners verblijf "weg, onbekend waar" en is het adres verlaten

### Requirement: Behoeften en hulpaanbod per persoon
Een persoon SHALL nul of meer behoeften hebben met een categorie (medisch, medicatie, water en voedsel, onderdak, vervoer, overig) en een tekst. Elke behoefte SHALL als afzonderlijke taak bij de coordinator binnenkomen. Een persoon SHALL nul of meer hulpaanbiedingen kunnen hebben; die leveren geen taak op.

#### Scenario: Medicatie nodig
- **WHEN** een hulpverlener bij Ria de behoefte "medicatie: insuline bijna op" vastlegt
- **THEN** verschijnt er een taak voor Ria in het overzicht van de coordinator en filtert de coordinator op behoefte medicatie en ziet hij Ria

### Requirement: Overzicht Mensen
De app SHALL een hoofdscherm "Mensen" hebben met alle personen, gesorteerd met de grootste zorg bovenaan, per persoon naam, gezondheid, verblijf, laatste contact en open behoeften. Snelfilters bovenaan SHALL het aantal tonen voor: zorg nodig, onbekend, geen contact.

#### Scenario: Overzicht openen
- **WHEN** de coordinator het scherm Mensen opent terwijl Piet zwaargewond is en Ali gezond
- **THEN** staat Piet boven Ali met gezondheid, verblijf en laatste contact zichtbaar

### Requirement: Filteren op mensen
Het overzicht SHALL filteren op: contact (nooit, langer dan een te kiezen aantal uren geleden), gezondheid, verblijf (inclusief een specifieke opvangplek), behoefte (categorie), groep en kwetsbaarheid. Filters SHALL te combineren zijn en het aantal treffers SHALL zichtbaar zijn. Een filter SHALL ook op de kaart toegepast kunnen worden.

#### Scenario: Wie heeft niemand gesproken
- **WHEN** de coordinator filtert op Groep 3 en contact langer dan 12 uur geleden of nooit
- **THEN** ziet hij precies de personen in Groep 3 zonder contact in de laatste 12 uur, met het aantal

#### Scenario: Wie zit in de sporthal
- **WHEN** de coordinator filtert op verblijf "Sporthal"
- **THEN** ziet hij alle personen die op die opvangpin verblijven

### Requirement: Zelf status doorgeven
Een hulpverlener die aan een persoon gekoppeld is SHALL vanaf het hoofdscherm met één tik "Ik ben in orde" kunnen doorgeven, wat gezondheid gezond en contact "zelf" vastlegt, en daarna optioneel zijn verblijf en behoeften kunnen aanpassen.

#### Scenario: Hulpverlener meldt zich
- **WHEN** Wim, gekoppeld aan zijn persoon, op "Ik ben in orde" tikt
- **THEN** toont Wim gezond met laatste contact zojuist (zelf) bij alle leden na synchronisatie

### Requirement: Geschiedenis per persoon
Van elke persoon SHALL de geschiedenis van contact, gezondheid, verblijf en behoeften zichtbaar zijn met tijdstip en auteur.

#### Scenario: Tijdlijn van een persoon
- **WHEN** een gebruiker de geschiedenis van Piet opent
- **THEN** ziet hij alle wijzigingen in tijdsvolgorde met wie ze maakte

### Requirement: Persoon verwijderen
Een beheerder SHALL een persoon kunnen verwijderen (bijv. dubbel ingevoerd). Een verwijderde persoon SHALL uit het overzicht en van de kaart verdwijnen; zijn open behoeften SHALL als taak vervallen.

#### Scenario: Dubbel ingevoerd
- **WHEN** Piet Jansen per ongeluk twee keer is ingevoerd en de beheerder er één verwijdert
- **THEN** staat Piet nog één keer in het overzicht en telt het adres nog één bewoner Piet
