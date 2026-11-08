# Tasks

## 1. Sorteren en zoeken in core

- [x] 1.1 Voeg `ContactImport.sortKey(given, family)` en `ContactImport.matchesQuery(given, family, query)` toe in `core/.../ContactImport.kt` (accenten/hoofdletters genegeerd, lege achternaam valt terug op voornaam, woorden in willekeurige volgorde) en schrijf unit-tests in `core` voor "Émile Bakker", "van der Berg", alleen voornaam, "vries jan"; verifieer met `./gradlew :core:test`
- [x] 1.2 Laat `Contacts.read` gebruikmaken van `sortKey` voor de volgorde; verifieer dat de lijst in de test met bovenstaande namen op Aalbers, Bakker, Piet, van der Berg staat

## 2. Selectie en lazy matching in het scherm

- [x] 2.1 Vervang `ContactImportHolder.unchecked` door `selected: Set<Long>` (standaard leeg) en een cache `rowCache: Map<Long, ImportRow>`; `resolve` en `reset` aanpassen (selectie blijft na Vernieuwen); verifieer dat een nieuw geopend scherm 0 geselecteerd toont
- [x] 2.2 Laad `Contacts.read` zonder volledige match; match rijen lazy op de achtergrond voor de zichtbare lijst en bij selecteren; contacten zonder adres krijgen direct `NO_ADDRESS`. Verifieer met `:app:connectedDebugAndroidTest` of handmatig dat 1000 testcontacten het scherm snel openen

## 3. Zoekveld, filters en knoppen

- [x] 3.1 Zoekveld op naam (doorzoekt alle contacten) en chips `Met adres / Alle / Geselecteerd (n)` die `Alle/Te doen/Gereed` vervangen; zonder zoekopdracht standaard "Met adres". Verifieer op emulator: typen vindt een contact zonder adres en de selectie blijft behouden bij leegmaken
- [x] 3.2 Knoppen "Selecteer zichtbare" (sluit duplicaten uit) en "Wis selectie"; teller "n geselecteerd · g gereed · t te doen" en "Importeer gereed (g)" op `selected ∩ gereed`. Verifieer op emulator met 100 contacten met adres
- [x] 3.3 Werk de helptekst in `HelpScreen.kt` bij voor de nieuwe werkwijze (zoeken, aanvinken, filters) en controleer dat de tekst klopt in de app

## 4. Afronding

- [ ] 4.1 Voer `./gradlew test` en `./gradlew :app:assembleDebug` uit; loop de scenario's van de delta-spec `people` na op de emulator
