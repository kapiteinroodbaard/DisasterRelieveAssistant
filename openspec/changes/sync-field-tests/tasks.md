# Tasks

## 1. Gemengde verbindingswegen

- [ ] 1.1 Drie toestellen: A met Wi-Fi Aware en Bluetooth, B alleen Bluetooth, C alleen Wi-Fi Aware (design D1); verifieer dat een wijziging op B binnen enkele minuten op C aankomt via A, en dat de geschiedenis op A "Bluetooth" (B) en "Wi-Fi Aware" (C) toont — vereist een derde echt toestel
- [ ] 1.2 Twee toestellen op hetzelfde wifi-netwerk met Bluetooth aan; wifi uitzetten op één toestel en later weer aan; verifieer dat de sync overschakelt naar Bluetooth en terug naar het wifi-netwerk zonder herstart van de inzet

## 2. Grote bestanden via Bluetooth

- [ ] 2.1 Alleen Bluetooth (wifi uit op beide); foto bij een testmarkering toevoegen; verifieer dat de foto aankomt en noteer de doorvoer (design D2)
- [ ] 2.2 Tijdens de foto- of kaartoverdracht een statuswijziging maken; verifieer dat die voorgaat
- [ ] 2.3 Kaartpakket via Bluetooth; Bluetooth halverwege uit en aan; verifieer in "Lopende overdrachten" dat de overdracht verdergaat vanaf de ontbrekende delen

## 3. Synchronisatie op de achtergrond

- [ ] 3.1 Toestel met `dumpsys deviceidle force-idle` in Doze; wijziging op het andere toestel; verifieer aankomst binnen enkele minuten (design D3)
- [ ] 3.2 Praktijktest: één toestel een uur met scherm uit, niet aan de lader; om de 15 minuten een wijziging op het andere toestel; verifieer dat alle wijzigingen aankomen zonder het scherm aan te zetten

## 4. Samenwerking tussen app-versies

- [ ] 4.1 Eén toestel met 2.5.0 (opnieuw geïnstalleerd en lid gemaakt via uitnodiging, design D4), de ander met de huidige versie; verifieer dat wijzigingen in beide richtingen aankomen
- [ ] 4.2 Event van een type dat 2.5.0 niet kent (bijv. `task_limit_set` uit 2.6.0) via het 2.5.0-toestel naar een derde toestel met de huidige versie; verifieer aankomst op het derde toestel en dat 2.5.0 blijft werken — vereist een derde echt toestel

## 5. Afronden

- [ ] 5.1 Resultaten per taak vastleggen; voor elke gevonden fout een fix in deze change (nieuwe design-beslissing, build met `scripts/release.sh`) of een aparte change
- [ ] 5.2 Testinstellingen en -data terugzetten (wifi-netwerk, Bluetooth, testpersonen)
