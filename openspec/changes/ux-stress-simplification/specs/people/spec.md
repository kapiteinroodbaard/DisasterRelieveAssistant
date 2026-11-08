## MODIFIED Requirements

### Requirement: Snelle invoer van mensen
De invoer SHALL in één reeks kunnen: adres kiezen, familienaam, een voornaamveld per persoon (er verschijnt steeds een nieuw leeg veld), groep of "geen". De hoofdknop SHALL "Opslaan" zijn en het scherm van het opgeslagen adres of de persoon openen; een tweede knop "+ Nog iemand invoeren" SHALL opslaan en direct een leeg formulier openen. De laatst gekozen groep (of "geen") SHALL als standaard worden voorgesteld. Bij een nieuwe persoon op een bestaand adres SHALL de familienaam van de bewoners voorgevuld zijn.

#### Scenario: Ledenlijst vooraf invoeren
- **WHEN** de coordinator "Kerkstraat 4" kiest, familienaam "Jansen", voornamen "Piet" en "Ria", Groep 3, en op "+ Nog iemand invoeren" tikt
- **THEN** bestaan Piet en Ria Jansen in Groep 3 op Kerkstraat 4, meldt de app "✓ 2 personen opgeslagen" en staat er een leeg formulier klaar met Groep 3 voorgesteld

#### Scenario: Eén gezin invoeren
- **WHEN** een hulpverlener een gezin invoert en op "Opslaan" tikt
- **THEN** zijn de personen opgeslagen en staat hij op het adresscherm van dat gezin

#### Scenario: Invoer zonder groep
- **WHEN** de coordinator bij de groep "geen" kiest en op "+ Nog iemand invoeren" tikt
- **THEN** bestaan de ingevoerde personen zonder groep en stelt het volgende formulier "geen" voor
