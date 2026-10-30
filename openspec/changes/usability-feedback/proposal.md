# Proposal

## Why

Na gebruik van 2.x blijken een aantal schermen voller en minder duidelijk dan nodig: grote knoppenrijen voor elke
statusoptie, velden en functies die niemand gebruikt (kwetsbaarheden, adres corrigeren), een onduidelijke
taakomschrijving en een eigen-statusvraag die altijd in beeld staat maar makkelijk genegeerd wordt. Daarnaast kan de
coordinator de naam van de community niet aanpassen.

## What Changes

- **Statuskeuzes als dropdown**: veiligheid van het pand, gezondheid en verblijf worden gekozen uit een dropdownmenu
  (gekozen waarde zichtbaar in zijn statuskleur) in plaats van een knop per optie, op het adresbezoek en het
  persoonsscherm. Contact blijft een actie (Gezien, Gebeld, Via een ander).
- **Kwetsbaarheden verdwijnen**: geen veld meer in Mensen invoeren en Persoon bewerken, geen weergave bij persoon en
  adresbezoek, geen filter "Kwetsbaar". Het veld blijft in het eventformaat bestaan (niet hernoemd) zodat oude events
  leesbaar blijven; nieuwe events sturen een lege lijst.
- **"Communitytaak" heet "gemeenschapstaak"** in de app.
- **Duidelijkere omschrijving van "status opnemen"**: de laatste twee zinnen worden herschreven en de omschrijving
  vertelt dat je het adres op de kaart aantikt om het adresbezoek (statusformulier) te openen.
- **"Bezoek afronden" sluit het adresbezoek** en keert terug naar het vorige scherm.
- **"Adres of positie corrigeren" vervalt** (scherm en requirement). Oude `address_corrected`-events blijven gelezen.
- **"Hoe gaat het met jou?" als blokkerende popup**: zolang de eigen status verouderd is, toont de app een popup die
  het gebruik tegenhoudt tot de vraag beantwoord is. "Ik ben in orde" beantwoordt direct; "Meer doorgeven" opent het
  eigen persoonsscherm, en de popup komt terug zodra je dat scherm verlaat zonder een nieuwe eigen status. Is de vraag
  beantwoord, dan is hij nergens zichtbaar tot de termijn weer verstreken is (de vaste kaart bovenaan Mensen vervalt).
- **Communitynaam wijzigen**: een potloodicoon achter de naam bovenaan het hoofdscherm laat een beheerder de naam
  aanpassen. Nieuw eventtype; oudere versies slaan het over en blijven de oude naam tonen.

## Capabilities

### New Capabilities
<!-- geen -->

### Modified Capabilities
- `people`: kwetsbaarheden verwijderd (requirement weg, persoon en filter aangepast); "Zelf status doorgeven" wordt
  een blokkerende popup die verborgen is na beantwoorden.
- `households`: adresbezoek met dropdowns, zonder kwetsbaarheden, en "Bezoek afronden" sluit het scherm; requirement
  "Adrespositie corrigeren" verwijderd.
- `task-coordination`: "communitytaak" heet "gemeenschapstaak"; nieuwe standaardomschrijving van "status opnemen".
- `community-identity`: beheerder kan de communitynaam wijzigen.

## Impact

- **Volgorde**: `people` wordt ook gewijzigd door de nog open change `import-contacts` ("Persoon als gemeenschapslid",
  "Filteren op mensen"). De delta's hier bouwen op die versie voort; archiveer `import-contacts` eerst.
- **Eventformaat**: nieuw event `community_renamed`; geen velden hernoemd of verwijderd. Compatibel met 2.x, dus
  MINOR-versie. Oudere toestellen tonen na een hernoeming de oude naam.
- **Code**: `core` (projectie van de nieuwe naam met beheerderscontrole, `PeopleFilter` zonder kwetsbaar,
  standaardomschrijving, labels), `app` (dropdown-widget, adresbezoek, persoonsscherm, invoerformulier, popup in het
  hoofdscherm, header met potlood, verwijderen correctiescherm).
