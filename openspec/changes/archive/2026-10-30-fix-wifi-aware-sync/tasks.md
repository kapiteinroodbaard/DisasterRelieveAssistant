# Tasks

## 1. Rolverdeling (sync)

- [x] 1.1 `AwareRoles.initiates(own, peer)` in `sync` (laagste node-tag start, design D2); verifieer met een unit-test (kleiner start, groter niet, gelijk niet) — `AwareRolesTest`

## 2. WifiAwareTransport

- [x] 2.1 Handshake "C" → "R" (design D1): responder registreert eerst aanvraag en serversocket en antwoordt "R"; initiator wacht maximaal 8 s op "R" en vraagt dan het datapad aan; verifieer in logcat dat de responder-aanvraag vóór het datapadverzoek van de initiator staat — 2026-10-30 21:04: responder-aanvraag van de Pixel steeds binnen 1 s na die van de tablet, geen "can't find a request" of "not found for ndpId" meer
- [x] 2.2 Alleen peers met een hogere node-tag als kandidaat melden (design D2)
- [x] 2.3 Bekende peers elke 30 s opnieuw melden; weg bij `onServiceLost` of na 10 minuten zonder nieuwe melding; leeg bij sluiten van het abonnement (design D3)
- [x] 2.4 Link-local adres met interface uit de LinkProperties; hooguit één responder per peer, opgeruimd na accept, fout of time-out (design D4)
- [x] 2.5 Bericht "P" met node-tag en digest van het toestel met de hogere tag naar de peers die hem bellen, bij elke nieuwe digest (design D5) — na een Pixel-wijziging om 21:04:07 belde de tablet om 21:04:08

- [x] 2.6 Aware-netwerk pas 3 s na het sluiten van de socket vrijgeven, aan beide kanten (design D6); verifieer dat de geschiedenis na een geslaagde sessie geen "Software caused connection abort" meer toont — met 2.6.3 sloten de sessies van 21:44–22:23 af zonder die fout

- [x] 2.7 Geen leeftijdsgrens voor bekende peers vanaf Android 12; opnieuw koppelen na 3 mislukte verbindingen; logging van ontdekken, verdwijnen, mislukte berichten en beëindigde sessies (design D3, D7) — in de duurtest greep het zelfherstel om 22:14 en 22:19 in, waarna de verbinding weer werkte

## 3. Verificatie

- [x] 3.1 Bouw met `scripts/release.sh patch`, installeer op Pixel 9 Pro XL en Pixel Tablet zonder gemeenschappelijk wifi en met Bluetooth uit; verifieer dat een wijziging op elk toestel binnen enkele minuten op het andere aankomt, dat dit na 15 minuten nog steeds werkt zonder herstart van de inzet, en dat de geschiedenis geen reeksen "Aware-datapad niet beschikbaar" meer toont — met 2.6.3 (2026-10-30): Pixel → tablet 3 s en tablet → Pixel 3 s direct na de start; na 35 minuten zonder activiteit, met meerdere Aware-MAC-wissels, Pixel → tablet 3 s en tablet → Pixel 11 s, zonder herstart van de inzet. Resterende losse fouten (een verouderde handle direct na een herstart van de peer, één ECONNREFUSED op een verlopen responder-poort) herstelden zich bij de volgende poging. Tussenversies: 2.6.1 (handshake, ~6 min vertraging), 2.6.2 (bericht "P", na 15 min stil)
