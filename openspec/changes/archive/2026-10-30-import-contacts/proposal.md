# Proposal

## Why

Bij een ramp kost het invoeren van de ledenlijst de coordinator veel tijd, terwijl de gegevens (naam en woonadres)
vaak al in zijn telefooncontacten staan. De ledenadministratie zelf draait op een ander systeem met wisselende velden
dat offline niet bereikbaar is. Door ruim van tevoren de contacten volgens een vaste standaard bij te houden en ze in
één keer te importeren, staat de community in een noodsituatie veel sneller klaar.

## What Changes

- **Mensen importeren uit Android-contacten** (alleen de coordinator, via Meer → Mensen importeren). De app vraagt pas
  dan toegang tot de contacten. Eén contact is één persoon: voornaam en achternaam uit de aparte naamvelden (een
  tussenvoegsel zoals "van der" hoort bij de achternaam), het woonadres uit het adresveld "Thuis" in de vorm
  "Straat Nr, Plaats" (zonder postcode). Telefoonnummers en andere velden worden niet gelezen.
- **Adres altijd via de offline adresindex**, net als bij handmatig zoeken: sleutel en positie komen uit de index, de
  sleutelberekening verandert niet. Importeren kan alleen als er een kaartpakket met adresindex op het toestel staat.
- **Controlelijst vóór het opslaan** met per contact een status: gevonden, controleren (plaats wijkt af), niet gevonden,
  geen thuisadres of staat al in Mensen. Een contact zonder gevonden adres wordt in de lijst opgelost (adres uit de
  index kiezen of op de kaart prikken) of uitgevinkt.
- **Gedeeltelijk en herhaald importeren**: "Importeer gereed (N)" slaat alleen de regels op die klaar zijn; een
  volgende import slaat personen over die met dezelfde naam op hetzelfde adres al bestaan. Handmatig gekozen of
  geprikte adressen worden per contactadres op het toestel onthouden.
- **Groep wordt optioneel**: een persoon kan zonder groep bestaan (geïmporteerde personen krijgen geen groep). In het
  eventformaat betekent groep 0 "geen groep", zodat oudere versies de events blijven lezen (geen MAJOR-versie). De app
  toont "Geen groep", het filter krijgt "Zonder groep" en het invoerformulier de keuze "geen". Een groep wordt later
  per persoon toegekend.
- **Bewust buiten scope**: groepen in bulk toekennen; telefoonnummers; import uit bestanden (vCard/CSV) of uit de
  ledenadministratie; personen bijwerken of verwijderen op basis van gewijzigde contacten.

## Capabilities

### New Capabilities
<!-- geen -->

### Modified Capabilities
- `people`: groep wordt optioneel (persoon, snelle invoer, filter); nieuwe requirement voor het importeren van mensen
  uit de contacten van de coordinator met controlelijst, adresoplossing via de adresindex en ontdubbelen.

## Impact

- **Eventformaat**: geen nieuwe eventtypes of velden; `person_added`/`person_updated` met `group = 0` voor "geen
  groep". Compatibel met 2.x, dus MINOR-versie.
- **Code**: `core` (projectie en `PeopleFilter` voor groep 0, ontdubbel- en adresparseerlogica met tests), `app`
  (nieuw importscherm, contactenlezer via `ContactsContract`, adresmatching met `AddressIndex`, lokale opslag van
  gekozen adressen, weergave "Geen groep" in Mensen, Persoon, filter en invoerformulier).
- **Rechten**: nieuwe runtime-toestemming `READ_CONTACTS`, alleen gevraagd bij het openen van de import.
- **Privacy**: geïmporteerde namen en adressen worden zoals alle personen naar alle leden gesynchroniseerd; de app leest
  uitsluitend naam en thuisadres.
