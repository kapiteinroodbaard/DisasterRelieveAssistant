# Design

## Context

Huidige toestellen: Pixel 9 Pro XL en Pixel Tablet (beide met Wi-Fi Aware), plus een
emulator die niet mee kan doen aan LAN-, Aware- of Bluetooth-sync. Meten gebeurt zoals bij `aware-per-peer-recovery`:
een wijziging op toestel A (gezondheid van een testpersoon via de dropdown), dan pollen tot het aantal events op
toestel B stijgt, en de geschiedenis op het synchronisatiescherm toont de gebruikte verbindingsweg. De gebruiker maakt
geen nieuwe contacten aan op de toestellen; tests gebruiken bestaande testpersonen en zetten hun status na afloop terug.

## Goals / Non-Goals

**Goals**
- Per situatie een herhaalbare test met een duidelijk criterium uit de spec.
- Fouten die de test vindt, verhelpen of als aparte change vastleggen.

**Non-Goals**
- Geautomatiseerde instrumentatietests over meerdere toestellen (de huidige JVM-simulatie met 30 nodes blijft de
  geautomatiseerde dekking).
- Nieuwe transportwegen of protocolwijzigingen.

## Decisions

### D1. Verbindingswegen per toestel afdwingen met systeeminstellingen
Een toestel "alleen Bluetooth" krijgt wifi uit (dus ook geen Wi-Fi Aware); "alleen Wi-Fi Aware" krijgt Bluetooth uit en
geen verbinding met een wifi-netwerk (wifi aan, maar losgekoppeld of een netwerk dat de andere niet gebruiken). Zo is
geen testschakelaar in de app nodig. Na afloop worden de instellingen teruggezet zoals ze waren.

### D2. Grote overdracht meten met een foto en een kaartpakket
Een foto (enkele MB) bij een testmarkering en een bestaand kaartpakket (tientallen MB) dienen als grote blobs. Gemeten
wordt de doorvoer via Bluetooth, of een nieuwe wijziging tijdens de overdracht voorgaat, en of de overdracht na het
uitzetten en weer aanzetten van Bluetooth verdergaat bij de ontbrekende delen (geen herstart vanaf 0).

### D3. Doze forceren met `dumpsys deviceidle`
`adb shell dumpsys deviceidle force-idle` zet het toestel direct in Doze; daarnaast een praktijktest van een uur met
scherm uit, niet aan de lader. Criterium: een wijziging op het andere toestel komt binnen enkele minuten aan. Het
toestel draait de inzet als voorgronddienst met partial wakelock; de test controleert of dat in Doze genoeg is.

### D4. Gemengde versies met de vorige uitgebrachte APK
Een toestel krijgt de vorige MINOR-versie (`dist/DisasterRelieveAssistant-v2.5.0.apk`), de andere de huidige. Een downgrade kan niet over
een installatie heen; het toestel wordt daarvoor opnieuw geïnstalleerd met de oude APK en lid gemaakt via een
uitnodiging (toestemming van de gebruiker om testcommunities en -data te verwijderen). Criterium: events van bekende
types komen in beide richtingen aan; events van een type dat de oude versie niet kent, bewaart en geeft die oude versie
door aan andere toestellen, zonder ze te tonen (`Projector` slaat ze al over).

## Risks / Trade-offs

- **Derde toestel**: zonder derde echt toestel kan de test met gemengde wegen alleen half (twee toestellen, elk met
  een andere weg aan, valt terug op de gemeenschappelijke weg). De test blijft open tot er een derde toestel is.
- **USB-verbinding tablet**: `adb install` op de tablet valt regelmatig weg; installeren gebeurt dan handmatig via
  `~/Sync/apps/Apks`.
- **Fabrikantspecifieke batterijbeperkingen** (o.a. Samsung, Xiaomi) zijn met Pixels niet te testen.

## Migration Plan

Geen; alleen spec en tests. Een eventuele fix volgt de gewone versie-regels (`scripts/release.sh`).
