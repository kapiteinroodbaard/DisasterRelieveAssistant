# Tasks

## 1. Vaste waarden en instellingen (D4)

- [ ] 1.1 `object Fixed` met intervallen, drempels en bron-URL's; velden uit `Settings` en `AppSettings` halen en oude prefs-sleutels verwijderen; alle gebruikers (`DeploymentService`, `MapTab`, `WeatherScreen`, `WeatherFetcher`, `MapPackages`, `CommunityLocationPicker`, `PeopleScreen`, `SyncScreen`) naar `Fixed`; verifieer met `./gradlew :app:assembleDebug`
- [ ] 1.2 `SettingsScreen` terugbrengen tot Weergave en Locatie delen; "Over" weg; verifieer op emulator dat er geen getallen of URL's meer staan

## 2. Scherm Gemeenschap (D5)

- [ ] 2.1 `Screen.Community` + `CommunityScreen` met naam, locatie, hoofdkwartier, weerregio, takenlimiet en gevarenzone; item in Meer alleen voor coordinators; verifieer op emulator als coordinator (item zichtbaar, takenlimiet wijzigen werkt) en in code dat het item voor hulpverleners ontbreekt
- [ ] 2.2 Helptekst bijwerken (gevarenzone en takenlimiet onder Meer → Gemeenschap)

## 3. Hulpaanbod (D6)

- [ ] 3.1 Hulpaanbod uit `PersonScreen`, `Person.offers`/`Offer` uit de projectie (events blijven geparsed zonder effect); test in `core` dat een log met `OfferAdded`/`OfferRemoved` zonder fout projecteert; verifieer met `./gradlew test`

## 4. Toelaten vanuit Mensen en "Wie is dit?" (D1, D2)

- [ ] 4.1 `Invites.PersonHint` en optioneel `JoinCode.suggestedPerson`; `Repository.admit(code, hint)` en `join` bewaren de hint; unit-test (core of app) dat een JoinCode zonder het veld en een met het veld beide parsen
- [ ] 4.2 `Screen.Admit(personId)`; stap "Wie is dit?" in `AdmitScreen` (voorstellen op naam, gestarte persoon bovenaan, zoeken, "Iemand van buiten de gemeenschap"); verifieer op emulator met een identiteits-QR uit een tweede emulator of via een testcode
- [ ] 4.3 "Iemand toelaten tot de app" in de keuze achter "+ Persoon" en "Deze persoon helpt mee" op het persoonsscherm van een niet-gekoppelde persoon; verifieer de scenario's "Toelaten vanuit Mensen" en "Toelaten vanaf het persoonsscherm"

## 5. "Ben jij dit?" (D1, D3)

- [ ] 5.1 Met hint: alleen de vraag "Ben jij …?" met adres en huisgenoten, "Ja, dat ben ik" koppelt en opent het persoonsscherm, "Nee" wist de hint; zonder geldige hint terugvallen op de zoekvraag; verifieer de scenario's uit community-identity "Hulpverlener koppelen aan een persoon"
- [ ] 5.2 Zonder hint: grote rijen met adres en huisgenoten, bevestiging bij "Ik sta er niet in" als er gelijkende namen zijn, "Later" als tekstlink; verifieer het scenario "Dubbel invoeren voorkomen" op emulator
- [ ] 5.3 Helptekst bijwerken: toelaten via Mensen en de vraag "Ben jij …?"

## 6. Afronding

- [ ] 6.1 `./gradlew test` en `./gradlew checkNoProprietaryDeps` groen; bouwen met `scripts/release.sh minor`
- [ ] 6.2 Handmatig op twee echte toestellen: toelaten vanaf een persoonsscherm, "Ben jij …?" bevestigen na de eerste sync, koppeling zichtbaar op het toestel van de coordinator
