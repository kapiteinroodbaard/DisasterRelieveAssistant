# Tasks

## 1. Gemeenschap verlaten

- [x] 1.1 Voeg in `Repository` een functie `leaveCommunity()` toe die `DeploymentService` stopt en daarna `ActivityManager.clearApplicationUserData()` aanroept (D1); verifieer dat `./gradlew :app:assembleDebug` slaagt
- [x] 1.2 Voeg onderaan `SettingsScreen` een gevarenzone toe (rode kaart zoals `DangerZone`) met "Gemeenschap verlaten" en een bevestigingsdialoog met "Verlaten" / "Annuleren" en de tekst dat alles van dit toestel verdwijnt en de app sluit (D4); verifieer op de emulator dat Annuleren niets wist en dat Verlaten de app sluit en bij heropenen het eerste scherm toont (spec community-identity "Gemeenschap verlaten") — gebouwd en gecompileerd, niet op emulator/toestel geverifieerd
- [x] 1.3 Werk de KDoc van `SettingsScreen` bij naar de gewijzigde spec app-settings "Instellingen per toestel" en verifieer dat de tekst klopt met het scherm

## 2. Scherm Gemeenschap

- [x] 2.1 Maak in `CommunityScreen` een `SettingRow(kopje, waarde, onChange)` met kopje in `titleMedium`, waarde in `bodyLarge` en één `OutlinedButton` "Wijzigen" van minstens 48 dp, en vervang `ValueRow` en losse `SectionTitle`s voor naam, locatie, weerswaarschuwingen en takenlimiet (D5); verifieer met een screenshot op de emulator dat geen waarde groter is dan zijn kopje — gebouwd en gecompileerd, niet op emulator/toestel geverifieerd
- [x] 2.2 Zet het hoofdkwartier in hetzelfde patroon (naam + adres als waarde, "Toon op kaart" en "Weghalen" bij het bewerken) en de takenlimiet als waarde met "Wijzigen" dat de keuzelijst opent; verifieer op de emulator dat instellen, wijzigen en weghalen van het hoofdkwartier en wijzigen van de takenlimiet blijven werken — gebouwd en gecompileerd, niet op emulator/toestel geverifieerd
- [x] 2.3 Vervang de `Hint`-uitleg op het scherm door `Notice` en verifieer met een screenshot dat de gevarenzone onderaan onveranderd werkt — gebouwd en gecompileerd, niet op emulator/toestel geverifieerd

## 3. Startscherm Nu

- [x] 3.1 Verwijder in `NowTab` de knop "Taken bekijken" onder "Je hebt geen taak"; verifieer op de emulator dat alleen de melding overblijft (scenario "Niets te doen") — gebouwd en gecompileerd, niet op emulator/toestel geverifieerd
- [x] 3.2 Toon in `NowTab` voor `isAdmin && state.admins.size == 1` een klikbare `Notice(WARNING)` "Je bent de enige coordinator. Maak nog iemand coordinator." die `Screen.Members` opent (D6); verifieer op de emulator dat de coordinator hem ziet, dat een tik Hulpverleners opent, en dat een hulpverlener zonder coordinatorrol hem niet ziet — gebouwd en gecompileerd, niet op emulator/toestel geverifieerd

## 4. Afronden

- [x] 4.1 Bump de versie (MINOR) en bouw met `scripts/release.sh minor`; verifieer dat `./gradlew test` en `./gradlew checkNoProprietaryDeps` slagen en de APK in `dist/` staat
