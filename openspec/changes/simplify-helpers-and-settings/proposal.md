# Proposal

## Why

Gebruikers zoeken "hulpverlener toevoegen" bij Mensen, maar het zit onder Meer → Hulpverleners. Het scherm "Wie ben jij?" wordt snel weggeklikt met "Ik sta er niet in", waardoor iemand dubbel in de app komt. De instellingen bevatten technische waarden (intervallen, drempels, bron-URL's) die een gebruiker niet hoeft te kennen en niet mag verstellen. Het hulpaanbod bij een persoon wordt niet gebruikt en maakt het persoonsscherm voller.

## What Changes

- **Iemand toelaten vanuit Mensen**: de knop "+ Persoon" biedt ook "Iemand toelaten tot de app"; het persoonsscherm van een niet-gekoppelde persoon heeft "Deze persoon helpt mee → toelaten". Meer → Hulpverleners blijft voor rollen en toegang.
- **Koppeling bij het toelaten**: na het scannen van de identiteits-QR kiest het lid dat toelaat "Wie is dit?" uit de personen (voorstellen op naam) of "Iemand van buiten". Dat voorstel reist mee in de uitnodigings-QR.
- **"Ben jij dit?" als één duidelijke vraag**: met een voorstel vraagt de app na de eerste synchronisatie alleen "Ben jij Ria Jansen? Kerkstraat 4 · woont met Piet Jansen" met "Ja, dat ben ik" / "Nee". Zonder voorstel: grote rijen met adres en huisgenoten, geen uitleg bovenaan, en een bevestiging voordat iemand met een gelijkende naam een nieuwe persoon maakt. "Later" wordt een kleine tekstlink.
- **Instellingen opgeschoond**: alleen thema en locatie delen blijven. Locatie-interval (60 s), drempel grijs (5 min), maximum verbindingen (4), weer verouderd (12 u) en de termijn "Hoe gaat het met jou?" (6 u) worden vaste waarden. Alle bron-URL's worden vast in de code. "Over Rampenhulp" verdwijnt uit Instellingen (blijft onder Meer).
- **Nieuw scherm "Gemeenschap"** (alleen coordinator, via Meer): naam, locatie, hoofdkwartier, weerregio, takenlimiet en de gevarenzone.
- **Hulpaanbod verdwijnt uit de app**: geen blok "Hulpaanbod" meer op het persoonsscherm. De events `offer_added`/`offer_removed` blijven leesbaar en worden genegeerd.

Geen eventtype of veld wordt hernoemd of verwijderd; de uitnodigings-QR krijgt een optioneel veld dat oudere versies negeren. MINOR-versie.

## Capabilities

### New Capabilities
- `app-settings`: welke instellingen een gebruiker per toestel heeft, welke waarden vast zijn, en het scherm Gemeenschap voor de coordinator.

### Modified Capabilities
- `community-identity`: toelaten ook vanuit Mensen en een persoon; voorstel "wie is dit?" bij het toelaten; koppelen bevestigen door de nieuwe gebruiker; gevarenzone verhuist naar het scherm Gemeenschap.
- `people`: zelfregistratie met één bevestigingsvraag en bescherming tegen dubbel invoeren; termijn "Hoe gaat het met jou?" vast; hulpaanbod vervalt.
- `location-sharing`: het interval is niet meer instelbaar.
- `task-coordination`: de takenlimiet staat op het scherm Gemeenschap.
- `app-distribution`: "Over Rampenhulp" alleen via Meer.

## Impact

- UI: `PeopleScreen` (keuzedialoog "+ Persoon"), `PersonScreen` (toelaten-knop, hulpaanbod weg), `MembersScreen`/`AdmitScreen` (stap "Wie is dit?"), `SelfSetup` (herontwerp), `SettingsScreen` (ingekort), nieuw `CommunityScreen`, `AppRoot` (Meer-item), `Nav`.
- Data: `Invites.JoinCode` met optioneel `suggestedPerson`; `Repository.join` bewaart het voorstel tot na de eerste synchronisatie; `AppSettings` verliest velden (oude waarden in de opgeslagen instellingen worden genegeerd).
- `map/`, `weather/`, `sync/`: bron-URL's en drempels als constanten in plaats van uit `AppSettings`.
- `core`: `Projector` negeert `OfferAdded`/`OfferRemoved` (of laat ze staan zonder UI); `Person.offers` kan blijven of weg. Tests aanpassen.
- Samenhang met `ux-stress-simplification`: gebruikt dezelfde woorden (coordinator, gemeenschap) en de gedeelde melding/ongedaan maken; de volgorde van Meer krijgt het item Gemeenschap erbij.
