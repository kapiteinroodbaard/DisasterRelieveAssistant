# Design

## Context

Zie proposal.md (Why) en de spec-delta's voor het gedrag. Relevante bestaande stukken:

- Statuskeuzes gebruiken `ChoiceGrid` (een raster van knoppen, gekozen optie gevuld in statuskleur): veiligheid in
  `AddressScreen`, gezondheid en verblijf in `PersonStatusEditor` (`PeopleWidgets`), gebruikt door adresbezoek en
  persoonsscherm. Verblijf "opvangplek", "bij iemand" en "ander adres" openen daarna een kiesdialoog. Contact
  (Gezien/Gebeld/Via een ander) zijn actieknoppen die elk een `PersonContact` vastleggen.
- Kwetsbaarheden zitten in `PersonAdded`/`PersonDetailsSet.vulnerabilities` (default leeg), `Person.vulnerabilities`,
  het invoerformulier, `DetailsDialog`, persoon- en adresscherm, de lijstregel en `PeopleFilter.vulnerable`.
- De standaardomschrijving van "status opnemen" is `Projector.STATUS_CHECK_DESCRIPTION`; taken worden bij elke
  projectie opnieuw opgebouwd, dus een nieuwe tekst geldt ook voor bestaande taken.
- "Hoe gaat het met jou?" is nu `SelfCheckCard` bovenaan Mensen (altijd zichtbaar voor een gekoppelde persoon) plus
  de notificatie uit `DeploymentService.watchSelfStatus`. "Verouderd" = laatste contact ouder dan
  `settings.selfStatusHours`.
- De communitynaam is `CommunityState.name`, gezet door `CommunityCreated`; de header in `AppRoot` toont hem.
  Onbekende eventtypes worden door oudere versies overgeslagen (zie `PeopleTest` "oude huisevents worden overgeslagen").

## Goals / Non-Goals

**Goals:**
- Eén herbruikbare dropdown voor statuskeuzes, met dezelfde kleuren en labels als nu.
- Geen eventtype of veld hernoemd of verwijderd; alles blijft leesbaar voor 2.x (MINOR-versie).

**Non-Goals:**
- Kwetsbaarheden of adrescorrecties uit bestaande events wissen.
- De behoeftecategorie in de behoeftedialoog (dat is een keuze bij het melden, geen status) en de contactknoppen
  (acties) omzetten naar dropdowns.

## Decisions

### D1. `StatusDropdown` in plaats van `ChoiceGrid` voor statussen
Een nieuwe composable `StatusDropdown(options, selected, label, color, onSelect)` op basis van
`ExposedDropdownMenuBox`: het veld toont de gekozen waarde met een gekleurde stip/achtergrond in de statuskleur, het
menu toont alle opties met hun kleur. Gebruikt voor veiligheid, gezondheid en verblijf; bij verblijf blijft de
bestaande kiesdialoog daarna openen voor opvangplek, bij iemand en ander adres. `ChoiceGrid` blijft bestaan voor de
behoeftecategorie.
- *Alternatief*: segmented buttons. Afgewezen: de gebruiker wil expliciet een dropdown, en zes verblijfsopties passen
  niet in één rij.

### D2. Kwetsbaarheden alleen uit de app, niet uit het eventformaat
`vulnerabilities` blijft in `PersonAdded`/`PersonDetailsSet` (default `emptyList()`), de app vult het niet meer en
`PersonDetailsSet` neemt bij bewerken de bestaande waarde ongewijzigd over (zodat een bewerking op een nieuw toestel
niets wist dat een ouder toestel nog toont). `Person.vulnerabilities` en de projectie blijven, maar geen enkel scherm
toont ze; `PeopleFilter.vulnerable` en de filterchip vervallen.

### D3. Communitynaam via nieuw event `community_renamed`
`CommunityRenamed(name: String)`; de projector past de naam toe als de auteur beheerder is en de getrimde naam niet
leeg is (laatste geldige wint, volgorde via HLC zoals elders), en zet een logboekregel in categorie gemeenschap. De
header toont een klein potlood (`Icons.Default.Edit`) achter de naam als `isAdmin`; tikken opent een tekstdialoog.
Oudere versies slaan het onbekende type over en houden de oude naam.
- *Alternatief*: `CommunityCreated` opnieuw uitgeven. Afgewezen: semantisch fout en zou door de projector genegeerd
  worden.

### D4. Blokkerende popup in het hoofdscherm
`SelfCheckCard` toont alleen nog "Wie ben jij?" (niet gekoppeld). Een nieuwe `SelfStatusGate` in `AppRoot` toont een
niet-wegklikbare `Dialog` (`dismissOnBackPress = false`, `dismissOnClickOutside = false`) zodra de gekoppelde persoon
een verouderde laatste melding heeft. De gate is niet actief zolang het eigen persoonsscherm bovenaan de back stack
staat (na "Meer doorgeven"), en ook niet tijdens "Wie ben jij?" en de eerste synchronisatie. Elke eigen
statuswijziging zet een nieuw laatste contact en maakt de vraag daarmee vanzelf "beantwoord". De verouderd-check
gebruikt dezelfde functie als de notificatie (gedeelde helper `selfStatusStale(person, hours, now)` in `core`, met
test), ververst elke minuut.

### D5. Overige kleine wijzigingen
- Labels: "Communitytaak" → "Gemeenschapstaak" in `Labels`, het takenscherm, de FAB en het lang-tikmenu op de kaart
  ("Gemeenschapstaak hier"). `TaskKind.COMMUNITY` en eventnamen blijven.
- Nieuwe `STATUS_CHECK_DESCRIPTION`: dezelfde vier punten, dan "Tik op de kaart op het adres (of kies hieronder
  "Adres openen") om het adresbezoek te openen. Vul daar ook de veiligheid van het pand in en tik op "Bezoek
  afronden". De taak rondt zichzelf af zodra er met iedere bewoner contact is geweest."
- "Bezoek afronden" doet na het vastleggen `nav.back()`.
- Het inklapblok "Adres of positie corrigeren" en de tekstdialoog verdwijnen uit `AddressScreen`; de projectie van
  `AddressCorrected` blijft.

## Risks / Trade-offs

- [Dropdown kost een extra tik per keuze] → bewuste keuze van de gebruiker; het scherm wordt korter, zodat er minder
  gescrold hoeft te worden.
- [Blokkerende popup op een moment dat iemand snel iets anders moet doen] → "Ik ben in orde" is één tik; de popup
  verschijnt alleen voor gekoppelde hulpverleners en pas na de ingestelde termijn.
- [Oudere toestellen tonen nog kwetsbaarheden en de oude communitynaam] → acceptabel tot iedereen bijgewerkt is.

## Migration Plan

Geen datamigratie. MINOR-versie. Archiveer `import-contacts` vóór deze change, omdat beide `people` wijzigen.
