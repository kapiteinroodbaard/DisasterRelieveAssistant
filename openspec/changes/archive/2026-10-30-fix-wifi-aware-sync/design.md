# Design

## Context

Zie proposal.md. Huidige stroom in `WifiAwareTransport` (design D4 van de eerste change):

- Elk toestel publiceert en abonneert op dienst "dra"; de service-info draagt community-tag, node-tag en digest.
- `connect()`: abonnee stuurt "C" via `SubscribeDiscoverySession.sendMessage` en vraagt direct een datapad aan als
  initiator; wacht op `onCapabilitiesChanged` met IPv6-adres en poort en verbindt via TCP.
- `respond()`: bij "C" opent de uitgever een `ServerSocket`, vraagt een datapad aan als responder met die poort en
  accepteert 30 s.
- `onServiceDiscovered` geeft een `PeerAdvert` met `seenAt = nu`; `PeerSelector` negeert adverts ouder dan 90 s.

Bewijs uit logcat (2026-10-30, Pixel 9 Pro XL en Pixel Tablet):
- 20:21:09.8 tablet start datapad (initiator); 20:21:10.7 Pixel `onDataPathRequest: can't find a request with
  specified pubSubId=1`; 20:21:17.0 pas de responder-aanvraag van de Pixel (bericht kwam ~7 s later aan).
- 20:16:35–36 en 20:17:08: beide toestellen vragen binnen een seconde een datapad naar elkaar aan; botsing.
- Pogingen komen in reeksen van ~3 (19:44–19:45, 20:08–20:09), daarna niets tot een herstart: de advert verloopt.
- 19:59:55 `connect failed: EINVAL` naar `fe80::…`.

## Goals / Non-Goals

**Goals:**
- Synchronisatie via Wi-Fi Aware lukt bij de eerste of tweede poging en blijft lukken zolang de toestellen bij elkaar
  zijn, zonder de inzet opnieuw te starten.
- Werkt minstens even goed met een toestel op 2.6.0.

**Non-Goals:**
- Wijzigingen aan LAN of Bluetooth, of aan de keuze van transport (`PeerSelector`, transportvoorkeur).
- Meerdere gelijktijdige Aware-verbindingen optimaliseren.

## Decisions

### D1. Handshake "C" → "R" vóór het datapad
- Initiator stuurt "C" en wacht op "R" van die peer in de `onMessageReceived` van het abonnement, maximaal
  `READY_TIMEOUT_MS` (8 s). Komt "R", dan vraagt hij het datapad aan. Komt er geen "R" (bijv. oudere versie of bericht
  verloren), dan vraagt hij het datapad toch aan, zoals nu.
- Responder registreert bij "C" eerst zijn aanvraag en serversocket en stuurt dan "R" via de publicatie-sessie naar
  de afzender.
- *Alternatief*: de responder registreert vooraf een aanvraag voor iedere peer. Afgewezen: een netwerkspecificatie
  zonder peer is verouderd en niet op alle toestellen ondersteund.

### D2. Rolverdeling: laagste node-tag start
Over Aware start alleen het toestel waarvan de eigen node-tag lexicografisch kleiner is dan die van de peer.
`onServiceDiscovered` meldt een peer met een hogere tag aan de engine; een peer met een lagere tag wordt niet als
kandidaat gemeld (die start zelf). De beslisregel staat als pure functie `AwareRoles.initiates(own, peer)` in `sync`
met een test. Gevolg: het toestel met de hogere tag toont de peer niet bij "Toestellen in de buurt" via Aware;
verbindingen van de peer verschijnen wel in de geschiedenis.

### D3. Peer blijft zichtbaar
De transport houdt per peer de laatste melding (handle, digest, tijd) bij. Een `Runnable` op de Aware-handler meldt
elke 30 s alle bekende peers opnieuw aan de engine met een verse `seenAt`, zolang het abonnement loopt. Een peer valt
weg bij `onServiceLost` (API 31+); alleen op oudere Android-versies ook als Aware hem 10 minuten niet opnieuw heeft
gemeld. (In 2.6.2 gold die grens overal; de duurtest liet zien dat Aware een peer in een rustige periode niet opnieuw
meldt, waardoor het bellen na precies 10 minuten stopte.)
Bij het sluiten van het abonnement wordt de lijst leeg gemaakt.

### D4. Link-local adres met interface en één responder per peer
- `connect()` bouwt het adres opnieuw met de interface uit `ConnectivityManager.getLinkProperties(network)`:
  `Inet6Address.getByAddress(null, addr.address, NetworkInterface.getByName(ifName))`.
- `respond()` houdt per `PeerHandle` hooguit één openstaande responder bij; een nieuwe "C" van dezelfde peer stuurt
  alleen opnieuw "R". Na accept, fout of time-out wordt de responder opgeruimd.

### D5. "P": nieuwe digest direct doorgeven aan wie ons belt
Gevonden bij de test van 2.6.1: de handshake werkt (responder binnen 1 s klaar), maar een wijziging op het toestel
met de hogere tag kwam pas na ~6 minuten aan. Het andere toestel belt alleen bij een afwijkende digest, en ziet die
pas als Aware de gewijzigde advertentie opnieuw meldt; de herhaling uit D3 meldt de oude digest. Daarom onthoudt het
toestel met de hogere tag de peers die hem bellen (`callers`) en stuurt bij elke nieuwe digest via zijn abonnement
"P" + node-tag + digest. De ontvanger werkt de digest van die peer bij en meldt hem aan de engine, die bij de
volgende ronde (2 s) belt. Oudere versies negeren het onbekende bericht.

### D6. Datapad pas na afsluiten vrijgeven
Gevonden bij de test van 2.6.2: na een geslaagde sessie meldde de responder "Software caused connection abort". Wie
als eerste klaar is, sluit de socket en geeft direct het Aware-netwerk vrij, waardoor de verbinding verdwijnt terwijl
de ander de sessie nog afsluit. Beide kanten geven het netwerk daarom pas 3 s na het sluiten van de socket vrij.

### D7. Zelfherstel na herhaald mislukken
Gevonden in de duurtest van 2.6.2: nadat beide toestellen hun Aware-MAC-adres hadden gewisseld
(`onInterfaceAddressChange`), mislukte elke poging binnen 15 ms en kwam "R" niet meer aan; een herstart van de inzet
hielp wel. Na 3 opeenvolgende mislukte verbindingen koppelt het transport Aware daarom opnieuw (publicatie, abonnement
en sessie nieuw, bekende peers leeg). Daarnaast logt het transport ontdekte en verdwenen peers, mislukte berichten en
beëindigde sessies (`DRA-sync`), zodat een volgende storing beter te volgen is.

## Risks / Trade-offs

- [Wachten op "R" maakt elke Aware-verbinding tot 8 s trager als de peer oud is] → alleen bij oude versies; na de
  update van alle toestellen is "R" er meestal binnen een seconde.
- [Rolverdeling: als het toestel met de lage tag geen verbinding meer opent (bijv. op maximum), synchroniseert het
  paar niet via Aware] → het maximum is 4; inkomende verbindingen worden altijd geaccepteerd; LAN en Bluetooth
  blijven werken.
- [Een weggelopen peer blijft op oudere Android tot 10 minuten zichtbaar] → mislukte pogingen krijgen de bestaande
  backoff van 30 s.

## Migration Plan

Geen datamigratie. PATCH-versie.
