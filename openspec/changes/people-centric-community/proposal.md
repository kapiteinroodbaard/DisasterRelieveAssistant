# Proposal

## Why

De app draait nu om huizen: contact, hulpvragen en groep horen bij een huis, en een bewoner heeft alleen een naam,
gezondheid en notities. De coordinator wil echter weten hoe het met de **mensen** gaat: of er met iemand contact is
geweest, hoe het met diens gezondheid is, waar diegene nu is en wat diegene nodig heeft. Mensen zijn bij een ramp vaak
niet thuis, dus dat beeld valt niet af te leiden uit huizen. De app is nog in bèta en wordt niet actief gebruikt, dus
het datamodel kan nu nog zonder migratie worden omgegooid.

## What Changes

- **Persoon centraal (gemeenschapslid)**: een persoon heeft voornaam, familienaam, groep, kwetsbaarheden (vrije labels
  zoals rolstoel of insuline) en optioneel een woonadres. Geen geboortedatum en geen telefoonnummer.
- **Vier statussen per persoon**: contact (wanneer, door wie, hoe: gezien, gebeld, via een ander of zelf), gezondheid
  (bestaande waarden), verblijf (thuis, op een opvang-/verzamel-/EHBO-pin, bij een ander gemeenschapslid of ander adres,
  weg en onbekend waar, onbekend; vrije tekst als terugval) en behoeften (categorie en tekst; elke behoefte wordt een
  taak). Hulpaanbod hoort ook bij een persoon.
- **Adres als eigenschap van een persoon**: adressen worden niet meer apart op de kaart gepind. Een adres wordt gekozen
  uit de offline adresindex of eenmalig op de kaart geprikt; medebewoners kiezen "zelfde adres als". Zolang er iemand
  woont verschijnt er vanzelf een icoon; anders verdwijnt het. Pandinformatie (veiligheid van het gebouw, foto's)
  hangt aan het adres. Een positiecorrectie geldt voor alle bewoners.
- **Bewoondheid op de kaart**: afgeleid uit het verblijf van de bewoners (bewoond, verlaten, deels bekend, onbekend) met
  het aantal mensen thuis; de kleur is de ernstigste zorg. Opvang- en verzamelpins tonen het aantal aanwezigen.
- **Nieuw hoofdscherm "Mensen"** met filters op contact (nooit, langer dan X uur geleden), gezondheid, verblijf,
  behoefte, groep en kwetsbaarheid. Het huisscherm wordt een **adresbezoek** met per bewoner de vier vragen.
- **Snelle handmatige invoer**: adres zoeken, familienaam en voornamen, groep, "Opslaan en volgende". Ook een persoon
  zonder adres toevoegen (bijv. aangetroffen in de opvang).
- **Hulpverlener gekoppeld aan persoon**: een hulpverlener die zelf gemeenschapslid is, kan aan zijn persoon gekoppeld
  worden en dan met één tik zijn eigen status doorgeven ("Ik ben in orde"). Vrijwilligers van buiten zijn geen persoon.
- **Taak "status opnemen" per adres**, automatisch afgerond zodra iedere bewoner een contact heeft.
- **BREAKING**: nieuwe eventtypes voor personen en adressen; de huisgerichte events (`house_created`, `house_contact`,
  `help_request_added` per huis, `houses_merged`, ...) vervallen zonder migratie. Oudere versies kunnen de nieuwe data
  niet lezen (MAJOR-versie). Dubbele-huizendetectie en samenvoegen vervallen: hetzelfde adres uit de index is
  automatisch hetzelfde adres.
- **Bewust buiten scope**: import uit de ledenadministratie; beperkte zichtbaarheid voor hulpverleners van buiten (de
  complete lijst staat op elk toestel, zoals nu met huizen).

## Capabilities

### New Capabilities
- `people`: gemeenschapsleden als personen met contact, gezondheid, verblijf, behoeften en kwetsbaarheden; invoer,
  zelf status doorgeven, statusgeschiedenis en het overzicht "Mensen" met filters.

### Modified Capabilities
- `households`: van huizen naar adressen als eigenschap van personen; automatisch kaarticoon met bewoondheid;
  adresbezoek-scherm; pandveiligheid en foto's per adres; dubbele huizen en huisfilters vervallen.
- `task-coordination`: "status opnemen" per adres met automatisch afronden; taken uit behoeften van personen in plaats
  van hulpvragen van huizen.
- `community-identity`: hulpverlener koppelen aan een persoon; gevarenzone wist "mensen en adressen" in plaats van
  "huizen en bewoners".
- `map-markers`: opvang-, verzamel- en EHBO-pins tonen het aantal aanwezigen en zijn kiesbaar als verblijfplaats.

## Impact

- `core`: `EventBody` (nieuwe events, oude huisevents verwijderd), `Projector` en `CommunityState` (nieuwe `Person`,
  `Address`, afgeleide bewoondheid en ernst), `Households.kt` (adressleutel, geen `DuplicateDetector` meer), tests.
- `app`: nieuw scherm `PeopleScreen` met filters en tabblad; `HouseDetailScreen` wordt adresbezoek; `HousesScreen` en
  invoerformulier herzien; `MapTab` (afgeleide adresiconen, bewoondheid, aantallen bij pins); `MembersScreen`
  (koppelen); taakweergave; gevarenzone; `AddressIndex` (adres kiezen bij invoer).
- `sync`: geen protocolwijziging; `WantedBlobs` volgt foto's per adres en per persoon.
- Versie: MAJOR-bump (2.0.0); bestaande testdata op toestellen moet gewist worden.
- Hangt af van `add-disaster-coordination-app`: die change moet eerst gearchiveerd (of gesynchroniseerd) zijn, omdat de
  hier gewijzigde capabilities daar zijn geïntroduceerd.
