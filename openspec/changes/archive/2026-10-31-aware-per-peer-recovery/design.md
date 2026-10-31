# Design

## Context

`WifiAwareTransport` (change fix-wifi-aware-sync, D7) houdt één `AtomicInteger failures` bij voor alle uitgaande
verbindingen en roept `reattach()` aan bij 3. `reattach()` sluit publicatie, abonnement en sessie, en daarmee ook
openstaande responders. Aan de responderkant wordt `onMessageSendFailed` alleen gelogd.

## Goals / Non-Goals

**Goals:**
- Een onbereikbare peer veroorzaakt hooguit eens per 5 minuten een herkoppeling, en nooit midden in een verbinding.
- De responder herstelt zich ook zelf na een MAC-wissel.

**Non-Goals:**
- De rolverdeling (laagste node-tag belt) of verloren "P"-berichten; dat zijn aparte punten.
- Het opnieuw koppelen zelf veranderen.

## Decisions

### D1. `ReattachPolicy` als pure klasse in `sync`
`ReattachPolicy(threshold = 3, cooldownMs = 5 min)` met:
- `connectFailed(peer, now, openConnections): Boolean` — telt per peer; `true` als de teller van die peer de drempel
  haalt, er geen verbinding open is en de vorige herkoppeling langer dan de rustperiode geleden is. Bij `true` gaat
  de teller van die peer naar nul en wordt het tijdstip onthouden.
- `connected(peer)` — teller van die peer op nul.
- `replyFailed(now, openConnections): Boolean` en `replyOk()` — dezelfde regel voor mislukte antwoorden van de
  responder (niet per peer: de verzender van een mislukt bericht is niet bekend).
- `reattached(now)` — onthoudt het tijdstip, ook bij herkoppeling om een andere reden.
Drempel niet gehaald door de rustperiode of open verbindingen: de teller blijft staan, zodat een volgende mislukking
na afloop van de rustperiode wel herkoppelt.

### D2. Gebruik in het transport
- `connect()`: bij een fout `policy.connectFailed(advert.nodeTag, now, open)`; bij succes `policy.connected(tag)`.
- Responder: `onMessageSendFailed` → `policy.replyFailed(now, open)`; `onMessageSendSucceeded` en een geaccepteerde
  inkomende verbinding → `policy.replyOk()`.
- `open` = aantal Aware-verbindingen dat nog niet gesloten is (teller in het transport, bij aanmaken +1, bij sluiten
  -1).

### D3. Nog staand datapad direct vrijgeven bij een nieuwe verbinding met dezelfde peer
Gevonden bij de test van 2.6.4: een tweede verbinding 2 s na een vorige sessie mislukte met `ECONNREFUSED` op de
poort van die vorige sessie, waarna de engine 30 s wachtte. Het datapad van de vorige sessie stond nog (3 s
vertraging uit fix-wifi-aware-sync D6) en Android koppelde de nieuwe aanvraag eraan. Het transport onthoudt daarom per
peer (apart voor bellen en antwoorden) het nog staande datapad en geeft het direct vrij zodra er een nieuwe verbinding
met die peer begint, en bij opnieuw koppelen.

### D4. Mislukt verbindingsverzoek ("C") snel opnieuw versturen
Gevonden bij de test van 2.6.5: 2 s na een geslaagde sessie kon het "C"-bericht niet verzonden worden
(`onMessageSendFailed`). De initiatiefnemer wachtte toch 8 s op "R", vroeg daarna een datapad aan dat de responder niet
kende ("can't find a request") en de engine wachtte 30 s; de volgende wijziging kwam pas na 25 s aan. Het transport
geeft elk "C" een eigen message-id, koppelt een mislukte verzending aan de wachtende peer en verstuurt het na 1 s
opnieuw (hooguit 3 keer). Lukt geen enkele verzending, dan faalt de verbinding meteen en telt ze mee voor
`ReattachPolicy` (een verlopen peer-handle geeft ook verzendfouten). Verzonden maar geen "R": zoals voorheen toch
verbinden.

## Risks / Trade-offs

- [Herstel duurt langer als er net herkoppeld is] → hooguit 5 minuten; de engine blijft intussen proberen.
- [Een langlopende verbinding stelt herstel uit] → bewust: een lopende overdracht is waardevoller.

## Migration Plan

Geen. PATCH-versie.
