# Proposal

## Why

Bij de tests van 2.6.0 op een Pixel 9 Pro XL en een Pixel Tablet (op 2026-10-30, zonder gemeenschappelijk wifi-netwerk
en met Bluetooth uit) lukte synchroniseren via Wi-Fi Aware maar af en toe. De meeste pogingen eindigden met
"Aware-datapad niet beschikbaar", en na ongeveer drie pogingen stopte het toestel met proberen ("Toestellen in de
buurt: Geen gevonden") tot de inzet opnieuw werd gestart. Logcat van beide toestellen wijst op vier oorzaken in
`WifiAwareTransport`:

1. De initiator vraagt het datapad aan direct nadat hij het verbindingsbericht stuurt. Aware-berichten komen soms pas
   6–7 seconden later aan; de responder heeft dan nog geen aanvraag klaarstaan en het framework weigert het datapad
   (`onDataPathRequest: can't find a request`).
2. Beide toestellen publiceren én abonneren en starten tegelijk een verbinding naar elkaar; de datapaden botsen.
3. Aware meldt een peer maar één keer (en opnieuw alleen bij een gewijzigde advertentie), terwijl de engine een
   advertentie na 90 seconden vergeet. Daarna ziet het toestel de peer niet meer.
4. Verbinden met het link-local IPv6-adres van de peer mislukt soms met `EINVAL` omdat de interface (scope) ontbreekt;
   en elk verbindingsbericht opent een nieuwe serversocket en aanvraag die 30 seconden blijven staan.

## What Changes

- **Handshake vóór het datapad**: de responder vraagt zijn datapad aan, opent een serversocket en antwoordt dan
  "klaar"; pas daarna vraagt de initiator het datapad aan. Zonder antwoord binnen de wachttijd mislukt de poging
  netjes en volgt later een nieuwe.
- **Vaste rolverdeling**: over Wi-Fi Aware start alleen het toestel met de laagste node-tag een verbinding; het andere
  toestel wacht en accepteert.
- **Peer blijft zichtbaar** zolang Aware hem niet als verdwenen meldt (met een maximum zonder nieuwe melding), zodat
  het toestel blijft proberen zonder herstart van de inzet.
- **Link-local adres met interface** en **één openstaande responder per peer**.

## Capabilities

### New Capabilities
<!-- geen -->

### Modified Capabilities
- `peer-sync`: synchronisatie zonder wifi-netwerk blijft werken zolang toestellen bij elkaar zijn, zonder de inzet
  opnieuw te starten.

## Impact

- **Code**: alleen `transport/WifiAwareTransport.kt` (plus een kleine, testbare hulpfunctie voor de rolverdeling in
  `sync`). Geen wijziging in sync-protocol of eventformaat.
- **Compatibiliteit**: het Aware-berichtenprotocol krijgt een antwoordbericht "klaar". Een oudere versie stuurt dat
  niet; een nieuwe initiator gaat na de wachttijd toch verder (zoals nu), dus Aware tussen oud en nieuw werkt minstens
  zo goed als nu. Een oude initiator naar een nieuwe responder werkt zoals nu. Geen wijziging in sync-protocol of
  eventformaat: PATCH-versie.
