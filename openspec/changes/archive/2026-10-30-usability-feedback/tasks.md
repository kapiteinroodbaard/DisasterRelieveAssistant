# Tasks

## 1. Core

- [x] 1.1 Event `CommunityRenamed(name)` met type `community_renamed`; projector past de naam toe alleen voor een beheerder en bij een niet-lege naam, met logboekregel; verifieer met tests (beheerder hernoemt, niet-beheerder genegeerd, lege naam genegeerd, encode/decode, event onbekend voor een decoder zonder het type wordt overgeslagen zoals bij oude huisevents)
- [x] 1.2 Gedeelde helper `selfStatusStale(person, hours, now)` en gebruik in `DeploymentService.watchSelfStatus`; verifieer met een unit-test (nooit gemeld, net gemeld, ouder dan termijn)
- [x] 1.3 `PeopleFilter.vulnerable` verwijderen en kwetsbaarheden nergens meer in filters gebruiken; `PersonDetailsSet` bij bewerken neemt bestaande kwetsbaarheden ongewijzigd over; verifieer met `PeopleFilterTest` en een `PeopleTest` dat bewerken eerdere kwetsbaarheden niet wist
- [x] 1.4 Nieuwe `STATUS_CHECK_DESCRIPTION` (design D5) en label "Gemeenschapstaak" in `Labels`; verifieer met een test die controleert dat de omschrijving "Bezoek afronden" en het aantikken van het adres op de kaart noemt

## 2. Statuskeuzes en adresbezoek

- [x] 2.1 `StatusDropdown` (design D1) en gebruik voor veiligheid in het adresbezoek en voor gezondheid en verblijf in `PersonStatusEditor` (adresbezoek en persoonsscherm), inclusief de kiesdialogen voor opvangplek, bij iemand en ander adres; verifieer op de emulator dat elke keuze vastgelegd wordt en in statuskleur zichtbaar is — geverifieerd op de emulator: veiligheid (Veilig), gezondheid (Lichtgewond) en verblijf (Thuis, "Bij iemand" opent de kiesdialoog) via dropdown, gekozen waarde met gekleurde stip
- [x] 2.2 "Bezoek afronden" sluit het adresscherm na vastleggen; verifieer op de emulator vanaf de kaart en vanaf een taak — geverifieerd op de emulator: vanaf de kaart terug op de kaart, vanaf "Adres openen" in een taak terug op de taak
- [x] 2.3 Inklapblok "Adres of positie corrigeren" en de tekstdialoog verwijderen; verifieer op de emulator dat het blok weg is en een bestaand adres met eerdere correctie nog goed staat — geverifieerd op de emulator: onderaan alleen nog foto's en tijdlijn; de projectie van address_corrected is ongewijzigd

## 3. Kwetsbaarheden en teksten

- [x] 3.1 Kwetsbaarheden weg uit Mensen invoeren, Persoon bewerken (dialoog), persoonsscherm, adresbezoek, lijstregel en filterpaneel; verifieer op de emulator dat er nergens meer een kwetsbaarheidsveld of -tekst staat — geverifieerd op de emulator: geen veld in Mensen invoeren en Persoon bewerken, geen filter "Kwetsbaar"; bewerken geeft bestaande kwetsbaarheden ongewijzigd mee (test in PeopleTest)
- [x] 3.2 "Communitytaak" → "Gemeenschapstaak" in takenscherm, FAB en het lang-tikmenu op de kaart; verifieer met `grep -ri communitytaak app/src/main core/src/main` (geen treffers in UI-teksten) en op de emulator — grep vindt geen "Communitytaak" meer; op de emulator "Gemeenschapstaak hier" in het lang-tikmenu

## 4. Hoe gaat het met jou?

- [x] 4.1 `SelfCheckCard` toont alleen nog "Wie ben jij?"; nieuwe `SelfStatusGate` in `AppRoot` met blokkerende popup volgens design D4 (niet wegklikbaar, uit op het eigen persoonsscherm, niet tijdens zelfregistratie en eerste sync); verifieer op de emulator met de termijn op 1 uur: popup verschijnt, "Ik ben in orde" laat hem verdwijnen, "Meer doorgeven" opent het persoonsscherm en de popup komt terug bij terug zonder wijziging, maar niet na een wijziging — geverifieerd op de emulator met de klok 7 uur vooruit: popup verschijnt en is niet weg te klikken, "Meer doorgeven" opent het eigen persoonsscherm en de popup komt terug zonder wijziging maar niet na een wijziging, "Ik ben in orde" legt gezond en zelf-contact vast; geen vaste kaart meer in Mensen

## 5. Communitynaam

- [x] 5.1 Potloodicoon achter de communitynaam in de header voor beheerders met tekstdialoog die `CommunityRenamed` uitgeeft; verifieer op de emulator als beheerder (naam wijzigt) en controleer dat een hulpverlener geen potlood ziet — geverifieerd op de emulator als beheerder (Woerden → Woerden West); dat een hulpverlener geen potlood ziet volgt uit de isAdmin-controle en de projectietest, nog te zien op een tweede toestel (6.1)

## 6. Integratie

- [x] 6.1 Bouw met `scripts/release.sh minor` en controleer op twee echte toestellen dat de nieuwe communitynaam en een status gekozen via dropdown na synchronisatie bij het andere toestel aankomen, en dat de popup op een gekoppeld toestel verschijnt na het verstrijken van de termijn — geverifieerd met 2.6.0 op Pixel 9 Pro XL (beheerder) en Pixel Tablet, sync via Wi-Fi Aware: de naam "Emmen Emmerdennen Test" en gezondheid "Lichtgewond" (via dropdown, Anna Jansen) kwamen op de tablet aan; met de termijn op 1 uur verscheen op de gekoppelde Pixel direct de popup ("laatste melding 3 u 19 min geleden"), terug sloot hem niet, "Ik ben in orde" wel. Daarna naam, status en termijn teruggezet
