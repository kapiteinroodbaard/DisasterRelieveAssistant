# Design

## Context

Zie proposal.md voor het waarom. Relevant uit de huidige code:

- Alles is een ondertekend event; `Projector.project` herberekent `CommunityState` volledig en slaat events over die
  niet te decoderen zijn ("onbekend type van een nieuwere app-versie"). Verwijderde eventtypes worden dus vanzelf
  genegeerd; er is geen migratiecode nodig.
- Huizen (`House`) dragen nu locatie, adres, groep, veiligheid, contact, hulpvragen/-aanbod, foto's en tijdlijn;
  `Person` heeft alleen naam, gezondheid en notities. Taken "status opnemen" (`status:<houseId>`) en hulpvragen
  (`help:<requestId>`) worden in de projector afgeleid.
- De offline adresindex (`AddressIndex`) bevat straat, huisnummer, postcode, plaats en positie, met een lokaal rowid
  per kaartpakket. Er is géén OSM-id opgeslagen, en twee pakketten van hetzelfde gebied geven andere rowids.
- Kaartpins van het type `shelter`, `assembly` en `first_aid` bestaan al.
- De hier gewijzigde capabilities zijn geïntroduceerd door `add-disaster-coordination-app`, die nog niet gearchiveerd
  is.

## Goals / Non-Goals

**Goals:**
- Eén bron van waarheid per persoon; adressen, bewoondheid, ernst en taken "status opnemen" volledig afgeleid in de
  projector, zodat offline invoer op meerdere toestellen zonder conflicten samenvloeit.
- Bestaande bouwstenen hergebruiken: adresindex, kaartpins, taakmodel, WIP-limiet, gevarenzone.

**Non-Goals:**
- Import uit de ledenadministratie.
- Rechten per persoon of beperkte zichtbaarheid voor hulpverleners van buiten.
- Migratie van bèta-data (huizen) naar personen.
- Wijzigingen aan het sync-protocol.

## Decisions

### D1. Adressleutel uit genormaliseerd adres, niet uit OSM-id
De sleutel van een adres uit de index is een hash van het genormaliseerde adres: `postcode + huisnummer` als er een
postcode is, anders `straat + huisnummer + plaats` (kleine letters, spaties en leestekens genormaliseerd). Een geprikt
adres krijgt een willekeurige sleutel; medebewoners verwijzen via "zelfde adres als" naar die sleutel.
- *Waarom*: twee toestellen met verschillende kaartpakketten komen zo op dezelfde sleutel uit zonder netwerk.
- *Alternatief*: het OSM-id in de index opnemen (Overpass levert het mee). Stabieler bij typfouten in OSM, maar vereist
  een nieuw indexformaat en herdownload van pakketten. Kan later, met de sleutel als terugval.

### D2. Adresgegevens reizen mee in het persoonsevent
Het event dat een woonadres zet, bevat de volledige adresverwijzing (sleutel, label, positie). Het adres bestaat in de
projectie zolang minstens één persoon ernaar verwijst. Pandgegevens (veiligheid, foto's, correcties) zijn aparte events
op de sleutel; ze blijven in de log maar zijn onzichtbaar zolang er niemand woont, en komen terug als er weer iemand
woont.
- *Alternatief*: een apart `address_created`-event. Afgewezen: dan ontstaan er weer losse "huizen" en dubbelingen
  bij offline invoer, precies wat de gebruiker niet wil.
- Een correctie (`address_corrected`) wint op tijd (HLC) van de positie in de persoonsevents, voor alle bewoners.

### D3. Nieuwe events (bèta, oude huisevents vervallen)
- Persoon: `person_added` (id, voornaam, familienaam, groep, kwetsbaarheden, optioneel adres),
  `person_details_set` (zelfde velden behalve adres, volledige vervanging), `person_address_set`,
  `person_removed` (alleen beheerder).
- Status: `person_contact` (soort: gezien, gebeld, via ander, zelf), `person_health_set`, `person_whereabouts_set`
  (soort, optioneel markerId, persoonId of adres, toelichting).
- Behoeften en aanbod: `need_added` (id, persoon, categorie, tekst), `offer_added`, `offer_removed`. Een behoefte wordt
  afgesloten via de bestaande taakafronding.
- Adres: `address_safety_set`, `address_photo_added`, `address_corrected`.
- Identiteit: `member_person_linked` (member, optioneel persoon; door het lid zelf of een beheerder).
- Vervallen: `house_*`, `person_renamed`, `person_notes_set`, `help_request_added`, `help_offer_*`, `houses_merged`.
  Oude events in een log worden door de projector overgeslagen (onbekend type).
- *Waarom* losse events per status in plaats van één "statusupdate": wijzigingen van twee hulpverleners aan verschillende
  aspecten van dezelfde persoon gaan dan niet verloren (laatste schrijver wint per aspect).

### D4. Contact als afgeleide plus expliciet event
`person_health_set` en `person_whereabouts_set` gelden ook als contact ("gezien"), tenzij het event `via: other`
draagt. "Bezoek afronden" op het adresscherm zendt een `person_contact` per bewoner die niet op "niet aangetroffen"
staat. Laatste contact = het meest recente van deze events.

### D5. Afgeleide adresstatus
Per adres berekent de projector: bewoners, aanwezigen (bewoners thuis plus personen die bij een bewoner verblijven of
dit adres als verblijf hebben), bewoondheid (bewoond, verlaten, deels bekend, onbekend volgens de spec) en ernst
(`Severity`, als nu, maar uit gezondheid, open behoeften en pandveiligheid). Per kaartpin van een opvangtype telt de
projector de verblijvende personen.

### D6. Taak "status opnemen" per adres, automatisch afgerond
Taak-id `status:<adressleutel>`. De projector maakt hem bij de eerste bewoner zonder contact (tijdstip = dat event),
markeert hem afgerond zodra iedere bewoner een contact na dat tijdstip heeft, en heropent hem als er een bewoner zonder
contact bijkomt. Een handmatige afronding blijft mogelijk. Afgeleid in plaats van een `task_completed`-event van de app:
het resultaat is dan op elk toestel gelijk, ongeacht wie welk contact vastlegde.

### D7. Behoefte als taak
Taak-id `need:<needId>`, `TaskKind.HELP_REQUEST` hernoemd naar `NEED` met de categorie in de titel. Locatie van de taak:
verblijfplaats van de persoon als die een positie heeft (pin, adres, ander lid), anders het woonadres, anders geen.

### D8. UI-opbouw
- Hoofdtabbladen: Kaart, Taken, **Mensen** (vervangt Huizen), Meer.
- Mensen: lijst met snelfilters en een filterpaneel; filterstatus gedeeld met de kaart (zoals `HouseFilterHolder` nu).
- Persoonsscherm: vier statussen met grote knoppen (patroon van het huidige huisscherm), kwetsbaarheden, behoeften,
  tijdlijn, "Dit ben ik" voor koppelen.
- Adresbezoek: het huidige herontworpen huisscherm, per bewoner contact/gezondheid/verblijf in compacte kaarten, plus
  "Bezoek afronden".
- Invoer: adres zoeken in de index (of prikken), familienaam, voornaamvelden, groep, "Opslaan en volgende".
- Een gekoppelde hulpverlener ziet bovenaan Mensen een kaart "Hoe gaat het met jou?" met "Ik ben in orde".

### D9. Kaartweergave
De huizenlaag wordt een adreslaag uit de projectie. Iconvorm per bewoondheid (gevuld, omlijnd, half, vraagteken), kleur
per ernst, getal voor aanwezigen. Opvangpins krijgen een getal-badge. Het actieve Mensen-filter dimt adressen zonder
treffers.

### D10. Versie en gevarenzone
MAJOR-bump naar 2.0.0. `DataCategory.HOUSES` wordt `people` (mensen, adressen, koppelingen, behoeften en hun taken);
oude waarde wordt niet meer ondersteund (bèta).

## Risks / Trade-offs

- [Typfouten in OSM of verschillende schrijfwijzen leveren twee adressleutels voor één pand] → "zelfde adres als" bij
  invoer; beheerder kan een persoon naar het juiste adres verplaatsen; OSM-id later toevoegen (D1).
- [Toestellen met 1.x en 2.x in één gemeenschap zien elkaars personen respectievelijk huizen niet] → in de release
  melden dat alle toestellen tegelijk naar 2.0 gaan en een nieuwe gemeenschap starten; bèta, dus acceptabel.
- [Automatisch afronden van "status opnemen" voelt onverwacht voor een hulpverlener die nog bezig is] → taak toont
  "afgerond: alle bewoners gesproken"; heropent vanzelf bij een nieuwe bewoner.
- [Complete ledenlijst op elk toestel, ook bij hulpverleners van buiten] → bewust uitgesteld (proposal); opslag blijft
  versleuteld.
- [Projectie wordt zwaarder door afgeleide adressen en tellingen] → lineair in het aantal personen; de 30-nodes-simulatie
  en een test met 1000 personen bewaken de projectietijd.
- [Change hangt op niet-gearchiveerde capabilities] → `add-disaster-coordination-app` eerst archiveren of syncen vóór
  deze change gearchiveerd wordt.

## Migration Plan

1. `add-disaster-coordination-app` archiveren of de specs syncen naar `openspec/specs/`.
2. Implementeren achter niets (bèta): oude huisevents worden genegeerd.
3. Release 2.0.0; op testtoestellen app-data wissen of een nieuwe gemeenschap aanmaken.
4. Terugdraaien = 1.x opnieuw installeren met gewiste data; er is geen productiedata.

## Open Questions

- Iconvormen en kleuren voor bewoondheid definitief vastleggen na een eerste test op een echt toestel (verandert spec
  noch aanpak).
