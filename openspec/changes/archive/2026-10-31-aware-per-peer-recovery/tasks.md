# Tasks

## 1. Beleid

- [x] 1.1 `ReattachPolicy` in `sync` (design D1); verifieer met unit-tests: drempel per peer, succes zet teller op nul, één slechte peer herkoppelt hooguit eens per rustperiode, geen herkoppeling met open verbindingen, responder na 3 mislukte antwoorden, `replyOk` zet terug — `ReattachPolicyTest` (o.a. één kapotte peer, een uur lang elke minuut een mislukking: 10–12 herkoppelingen in plaats van 20)

## 2. Transport

- [x] 2.1 `WifiAwareTransport` gebruikt `ReattachPolicy` voor uitgaande fouten, mislukte en geslaagde antwoorden en telt open verbindingen (design D2); de oude gedeelde teller vervalt — open verbindingen geteld via de `onClose` van `StreamConnection` (één keer per verbinding; `SyncSession` en de engine sluiten altijd)

- [x] 2.2 Nog staand datapad per peer direct vrijgeven bij een nieuwe verbinding met die peer en bij opnieuw koppelen (design D3); verifieer dat twee wijzigingen kort na elkaar allebei binnen seconden aankomen — 2.6.6: vier wijzigingen Pixel → tablet met ~28 s tussenruimte, elk 2–3 s

- [x] 2.3 Mislukt "C"-bericht na 1 s opnieuw versturen, hooguit 3 keer; zonder verzonden "C" meteen falen en meetellen voor `ReattachPolicy` (design D4); verifieer met dezelfde test als 2.2 — 2.6.5 had hier nog 25 s (mislukt "C"); 2.6.6 elke keer 2–3 s, geen fouten in logcat

## 3. Verificatie

- [x] 3.1 Bouw met `scripts/release.sh patch`, installeer op Pixel 9 Pro XL en Pixel Tablet; verifieer dat synchronisatie in beide richtingen binnen seconden werkt en dat logcat bij herkoppelen de reden en peer toont — 2.6.6 op beide toestellen: tablet → Pixel twee keer 3 s, Pixel → tablet vier keer 2–3 s; geen herkoppeling nodig in deze test (reden-regel "3 mislukte pogingen naar <peer>" in de code)
