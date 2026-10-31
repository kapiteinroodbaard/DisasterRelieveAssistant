# Proposal

## Why

Sinds 2.6.3 koppelt `WifiAwareTransport` Aware opnieuw na 3 opeenvolgende mislukte verbindingen. Dat herstelde de
synchronisatie na een MAC-wissel, maar heeft twee zwakke plekken die in een inzet met veel toestellen zwaar wegen:

1. De teller is gedeeld over alle peers. Eén peer die nooit lukt (oude versie, ver weg, kapot) laat het toestel steeds
   opnieuw koppelen; daarbij breken ook lopende verbindingen met andere peers af.
2. Alleen de initiator herstelt zichzelf. In de duurtest van 2.6.3 logde de responder tientallen keren "antwoord niet
   verzonden" en werkte het pas weer doordat de andere kant opnieuw koppelde.

## What Changes

- **Teller per peer**: opnieuw koppelen pas na 3 opeenvolgende mislukkingen naar dezelfde peer; een geslaagde
  verbinding met die peer zet zijn teller op nul.
- **Rustperiode en geen onderbreking**: hooguit eens per 5 minuten opnieuw koppelen, en nooit zolang er een
  Aware-verbinding open is.
- **Ook de responder herstelt**: na 3 opeenvolgende mislukte antwoorden (zonder geslaagde inkomende verbinding
  ertussen) koppelt ook de responder opnieuw, met dezelfde regels.

## Capabilities

### New Capabilities
<!-- geen -->

### Modified Capabilities
- `peer-sync`: een peer die niet bereikbaar is, verstoort de synchronisatie met andere toestellen niet.

## Impact

- **Code**: nieuwe pure klasse `ReattachPolicy` in `sync` (met unit-tests) en gebruik in `WifiAwareTransport`.
- Geen wijziging in berichten, sync-protocol of eventformaat: PATCH-versie.
