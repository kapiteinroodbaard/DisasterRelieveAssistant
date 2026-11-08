# Tasks

## 1. Gemengde verbindingswegen

- [x] 1.1 Drie toestellen: A met Wi-Fi Aware en Bluetooth, B alleen Bluetooth, C alleen Wi-Fi Aware (design D1); verifieer dat een wijziging op B binnen enkele minuten op C aankomt via A, en dat de geschiedenis op A "Bluetooth" (B) en "Wi-Fi Aware" (C) toont — vereist een derde echt toestel
  - Resultaat: Deels (31-10-2026, 2.6.6): wijziging op B (FP4, alleen Bluetooth) kwam na ~1,5 min via Bluetooth op A (Pixel 9) en daarna op C (tablet) aan. De Wi-Fi Aware-schakel A↔C is niet apart bewezen: beide toestellen zaten op NLDEMBR154, dus liep het via het wifi-netwerk; op WRES (te streng) vonden ze elkaar niet via Aware.
- [x] 1.2 Twee toestellen op hetzelfde wifi-netwerk met Bluetooth aan; wifi uitzetten op één toestel en later weer aan; verifieer dat de sync overschakelt naar Bluetooth en terug naar het wifi-netwerk zonder herstart van de inzet
  - Resultaat: Geslaagd: wifi uit op de tablet, wijziging kwam binnen ~1,5 min via Bluetooth aan; wifi weer aan, volgende wijziging via het wifi-netwerk; geen herstart van de inzet nodig.

## 2. Grote bestanden via Bluetooth

- [x] 2.1 Alleen Bluetooth (wifi uit op beide); foto bij een testmarkering toevoegen; verifieer dat de foto aankomt en noteer de doorvoer (design D2)
  - Resultaat: Geslaagd: foto (app verkleint tot max. 500 KB) kwam via Bluetooth aan met wifi uit; doorvoer ca. 25 KB/s (gemeten aan een kaartpakket van ~12 MB).
- [x] 2.2 Tijdens de foto- of kaartoverdracht een statuswijziging maken; verifieer dat die voorgaat
  - Resultaat: Geslaagd: statuswijziging tijdens de overdracht stond binnen 12 s op het ontvangende toestel.
- [x] 2.3 Kaartpakket via Bluetooth; Bluetooth halverwege uit en aan; verifieer in "Lopende overdrachten" dat de overdracht verdergaat vanaf de ontbrekende delen
  - Resultaat: Geslaagd: Details stond op 27% vóór Bluetooth uit (30 s) en op 68% erna; de overdracht ging door vanaf de ontbrekende delen.

## 3. Synchronisatie op de achtergrond

- [x] 3.1 Toestel met `dumpsys deviceidle force-idle` in Doze; wijziging op het andere toestel; verifieer aankomst binnen enkele minuten (design D3)
  - Resultaat: Geslaagd: in diepe Doze (`force-idle`) kwam de wijziging binnen ~1 min aan.
- [x] 3.2 Praktijktest: één toestel een uur met scherm uit, niet aan de lader; om de 15 minuten een wijziging op het andere toestel; verifieer dat alle wijzigingen aankomen zonder het scherm aan te zetten
  - Resultaat: Geslaagd (afgerond na overleg): drie wijzigingen (16:32, 16:47, 17:03) kwamen aan op de FP4 met scherm uit en gesimuleerd niet aan de lader (`dumpsys battery unplug`), beide toestellen op 206 events.

## 4. Samenwerking tussen app-versies

- [x] 4.1 Eén toestel met 2.5.0 (opnieuw geïnstalleerd en lid gemaakt via uitnodiging, design D4), de ander met de huidige versie; verifieer dat wijzigingen in beide richtingen aankomen
  - Resultaat: Vervallen: de app is nog niet in gebruik, oudere versies hoeven niet te worden getest.
- [x] 4.2 Event van een type dat 2.5.0 niet kent (bijv. `task_limit_set` uit 2.6.0) via het 2.5.0-toestel naar een derde toestel met de huidige versie; verifieer aankomst op het derde toestel en dat 2.5.0 blijft werken — vereist een derde echt toestel
  - Resultaat: Vervallen: zie 4.1.

## 5. Afronden

- [x] 5.1 Resultaten per taak vastleggen; voor elke gevonden fout een fix in deze change (nieuwe design-beslissing, build met `scripts/release.sh`) of een aparte change
  - Resultaat: Gedaan: resultaten hierboven. Bevinding: Android zet Bluetooth zelf 5 min na het aanzetten uit zonder verbonden toestellen (`BluetoothAutoOff`), waardoor de sync stilvalt; tijdens de tests is dit opgevangen met een herhaald `svc bluetooth enable`. Geen codefout gevonden die een fix vroeg; of de app hierop moet reageren (bijv. melding) is een aparte change.
- [ ] 5.2 Testinstellingen en -data terugzetten (wifi-netwerk, Bluetooth, testpersonen)
