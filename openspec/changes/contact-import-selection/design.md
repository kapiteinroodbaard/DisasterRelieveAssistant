# Design

## Context

Zie proposal.md. Nu zet `ContactImportScreen` alle contacten via `ContactMatcher` om in `ImportRow` (adresindex-zoekactie per contact, met voortgangsbalk) en houdt `ContactImportHolder.unchecked` de uitzonderingen bij. `Contacts.read` sorteert op `familyName.lowercase()` en dan `givenName`; lege achternamen sorteren daardoor allemaal vooraan.

## Goals / Non-Goals

**Goals:**
- Selectie als positieve verzameling, bewaard zolang de app draait (zoals nu `ContactImportHolder`).
- Snel openen bij 1000+ contacten.
- Sorteer- en zoeklogica in `core` zodat die op de JVM te testen is.

**Non-Goals:**
- Andere adrestypen dan Thuis lezen (Werk/Overig/eigen label); later te doen.
- Wijzigingen aan events, projector of sync.
- Letternavigatie (fast scroll) in de lijst.

## Decisions

**D1. `selected: Set<Long>` op `contactId`.** Vervangt `unchecked`. Selectie hangt aan het contact, niet aan een zichtbare rij, dus zoeken en filteren verliezen niets. Alternatief (selectie per filter) is verwarrend. Duplicaten ("staat al in Mensen") blijven uitgeschakeld en tellen nooit mee.

**D2. Eén sleutel voor sorteren en zoeken in `core` (`ContactImport.sortKey` / `matchesQuery`).** Sleutel = achternaam, dan voornaam, genormaliseerd (kleine letters, accenten weg, zoals het bestaande `normalize`). Een lege achternaam valt terug op de voornaam als eerste sleutel, zodat "Piet" bij de P staat. Zoeken is een gedeeltelijke overeenkomst op alle woorden van "voornaam achternaam" (normalized, volgorde-onafhankelijk), zodat "vries jan" en "jan de vr" beide werken. Het tonen blijft "Voornaam Achternaam"; de sortering is alleen verborgen.

**D3. Lazy matchen.** `Contacts.read` levert meteen alle `Entry`s (goedkoop). `ImportRow` wordt per contact berekend en gecachet in de holder, alleen voor (a) contacten in de zichtbare lijst na filter/zoek op een achtergrondthread en (b) contacten die geselecteerd worden. Contacten zonder adres hoeven niet naar de index (status `NO_ADDRESS`). De voortgangsbalk blijft voor het eerste filter. Alternatief: alles vooraf matchen zoals nu; bij 1000 contacten onnodig traag. Onthoudtabel en `resolve` (huisgenoten) werken op de gecachete rijen; een contact zonder rij wordt eerst gematcht.

**D4. Filters.** `MET_ADRES` (standaard, `homeAddress != null`), `ALLE`, `GESELECTEERD`. Een niet-lege zoekopdracht negeert het adresfilter maar niet `GESELECTEERD` (zoeken binnen de selectie). "Selecteer zichtbare" werkt op de lijst na filter+zoek, zonder duplicaten. Statusbadge (gevonden/controleren/niet gevonden) blijft op de regel; de oude chips "Te doen/Gereed" vervallen.

**D5. Teller en knop.** Bovenaan: "n geselecteerd · g gereed · t te doen". "Importeer gereed (g)" telt `selected ∩ ready ∩ geen duplicaat`.

## Risks / Trade-offs

- [Zichtbare rijen matchen kost tijd bij "Alle" met 1000 contacten] → matchen gebeurt per rij bij het in beeld komen en wordt gecachet; "Selecteer zichtbare" matcht de rest op de achtergrond met voortgangsindicator.
- [Een lid heeft zijn adres onder Werk/Overig] → vindbaar via zoeken (D4); adrestype uitbreiden is bewust buiten scope.
- [Selectie blijft bewaard na Vernieuwen] → `reset()` wist de selectie niet; alleen rijen en cache worden ververst, zodat werk niet verloren gaat. Opgeruimd bij "data wissen".
