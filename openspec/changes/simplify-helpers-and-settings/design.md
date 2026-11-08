# Design

## Context

- Toelaten: `AdmitScreen` scant de identiteits-QR, `Repository.admit` legt `MemberAdded` vast en geeft een `Invites.JoinCode` (community, sleutel, `memberAdded`-event) als QR terug. `Invites` gebruikt `Json { ignoreUnknownKeys = true }`, dus een extra optioneel veld is leesbaar voor oudere versies.
- Koppelen: de projector accepteert `MemberPersonLinked` van het lid zelf of van een coordinator (`Projector`, `e.author == b.member || admin(e.author)`). Een gewone hulpverlener die toelaat mag een ander dus niet koppelen.
- `SelfSetupScreen` toont zoekveld, kaarten met een klein "Dit ben ik", knoppen "Mezelf toevoegen bij familie…", "Ik sta er niet in…" en "Later". `MainScaffold` opent het automatisch zodra `needsSelf` geldt (na de eerste sync).
- `AppSettings.Settings` bevat naast gebruikersinstellingen technische waarden en zes bron-URL's; gebruikt in `DeploymentService`, `MapTab`, `WeatherScreen`, `WeatherFetcher`, `MapPackages`, `CommunityLocationPicker`, `PeopleScreen`.
- Gemeenschapsinstellingen staan nu verspreid: naam (potlood in de bovenbalk), locatie (Kaartpakketten), weerregio (Weer), hoofdkwartier/takenlimiet/gevarenzone (Instellingen).
- Hulpaanbod: `OfferAdded`/`OfferRemoved` in `EventBody`, `Person.offers` in de projector, UI alleen in `PersonScreen`.

## Goals / Non-Goals

**Goals:**
- Koppeling bij toelaten zonder projectorwijziging: oudere versies accepteren de koppeling.
- Geen eventtypes hernoemen of verwijderen.

**Non-Goals:**
- Bestaande koppelregels in de projector verruimen.
- Hulpaanbod uit oude eventlogs wissen.
- De woorden en meldingen uit `ux-stress-simplification` (die change regelt ze); deze change gebruikt waar dat al kan "coordinator" en "gemeenschap" in nieuwe teksten.

## Decisions

### D1. Voorstel "wie is dit?" in de uitnodigings-QR
`JoinCode` krijgt `val suggestedPerson: PersonHint? = null` met `PersonHint(id, name, address, housemates: List<String>)`. `AdmitScreen` krijgt na de bevestiging een stap "Wie is dit?": rijen met voorstellen (`NameParser.matches` op de naam uit de identiteits-QR, plus de persoon vanwaar het toelaten startte bovenaan), een zoekveld, en "Iemand van buiten de gemeenschap". Pas daarna `repo.admit(c, hint)` en de uitnodigings-QR. Een al gekoppelde persoon is niet te kiezen.
- `Repository.join` bewaart de hint in de prefs (`suggested_person`). Na de eerste sync toont `SelfSetupScreen` met hint en zonder koppeling alleen de vraag "Ben jij {name}?" met adres en huisgenoten. "Ja, dat ben ik" legt `MemberPersonLinked(me, id)` vast vanaf het eigen toestel (dus geldig volgens de bestaande regel) en opent het persoonsscherm; "Nee" wist de hint en toont de gewone zoekvraag. Bestaat de persoon nog niet in de projectie (sync onvolledig), dan valt het scherm terug op de zoekvraag.
- *Alternatief*: de toelatende hulpverlener koppelt zelf. Afgewezen: vraagt een projectorwijziging die oudere toestellen niet kennen, waardoor de koppeling per versie verschilt.

### D2. Toelaten vanuit Mensen en het persoonsscherm
`Screen.Admit` krijgt `val personId: String? = null`. De keuzedialoog achter "+ Persoon" (PeopleScreen) krijgt "Iemand toelaten tot de app" (voor iedereen; toelaten mag elk lid). `PersonDetailScreen` toont bij een persoon zonder `linkedMember` een knop "Deze persoon helpt mee → toelaten tot de app" in het blok onder de status, die `Screen.Admit(personId)` opent.

### D3. "Wie ben jij?" zonder voorstel
- Geen uitleg bovenaan, één regel titel "Zoek je naam".
- Rijen: grote `ListItem` met naam (titleMedium), adres en "woont met …" (huisgenoten), hele rij aantikbaar; al gekoppeld = uitgegrijsd met "al gekoppeld aan …".
- "Ik sta er niet in: mezelf invoeren" is een `OutlinedButton` onder de lijst. Staan er treffers (of personen met dezelfde familienaam), dan eerst een dialoog "Er staat al een {naam} in de app. Toch een nieuwe persoon maken?" met "Ja, nieuwe persoon" / "Terug".
- "Mezelf toevoegen bij familie …" blijft, als rij onder de treffers ("Hoort bij familie Jansen, Kerkstraat 4").
- "Later" wordt een `TextButton` onderaan; hint "Je kunt dit later doen via Mensen" vervalt (SelfCheckCard op Mensen blijft).

### D4. Vaste waarden
Nieuw `object Fixed` in `data/AppSettings.kt` met `LOCATION_INTERVAL_SEC = 60`, `STALE_MINUTES = 5`, `MAX_CONNECTIONS = 4`, `WEATHER_STALE_HOURS = 12`, `SELF_STATUS_HOURS = 6` en de zes URL's. De velden verdwijnen uit `Settings`; `AppSettings.update` verwijdert de oude prefs-sleutels (zoals nu al met `appLock`). Gebruikers van de velden lezen `Fixed`. `DeploymentService` herstart de locatie alleen nog op `locationPaused`.

### D5. Scherm Gemeenschap
Nieuw `Screen.Community` → `CommunityScreen`, in Meer alleen voor coordinators (onder Hulpverleners). Secties: Naam (tekst + "Wijzigen", hergebruik `TextDialog` en `CommunityRenamed`), Locatie (label + "Wijzigen" → `Screen.MapPackages`, waar de locatiekiezer al zit), Hoofdkwartier (`HeadquartersSection` verhuist uit Settings), Weerwaarschuwingen (regio + "Wijzigen" → `WarningRegionDialog`, zelfde afhandeling als WeatherScreen), Takenlimiet, Gevarenzone. Het potlood in de bovenbalk blijft.

### D6. Hulpaanbod
Blok "Hulpaanbod" en de dialoog uit `PersonScreen`. In de projector blijven `OfferAdded`/`OfferRemoved` geparsed maar zonder effect; `Person.offers` en `Offer` vervallen, tijdlijnregels voor hulpaanbod ook. Test: een log met `OfferAdded` projecteert zonder fout en zonder hulpaanbod.

## Risks / Trade-offs

- [Hint verwijst naar een persoon die later gewist of samengevoegd is] → Persoon niet in projectie of al gekoppeld: hint negeren, gewone vraag tonen.
- [Coordinator verliest instelbare URL's] → Een gewijzigd bronadres vraagt een nieuwe APK; geaccepteerd door de opdrachtgever.
- [Volgorde met `ux-stress-simplification`] → Beide wijzigen Meer, PersonScreen en SettingsScreen. Deze change eerst bouwen; de andere houdt bij toepassen rekening met het item Gemeenschap en het ontbrekende hulpaanbod.
