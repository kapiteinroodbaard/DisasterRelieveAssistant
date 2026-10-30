# Spec Delta

## MODIFIED Requirements

### Requirement: Synchronisatie zonder wifi-netwerk
Toestellen zonder gemeenschappelijk wifi-netwerk SHALL elkaar in de nabijheid vinden en synchroniseren via Wi-Fi Aware wanneer beide dit ondersteunen, en anders via Bluetooth. Zolang twee toestellen bij elkaar in de buurt zijn SHALL de app blijven proberen te synchroniseren, zonder dat de gebruiker de inzet opnieuw hoeft te starten. Over Wi-Fi Aware SHALL steeds één van beide toestellen de verbinding starten, zodat ze elkaar niet tegelijk proberen te bereiken.

#### Scenario: Twee hulpverleners op straat
- **WHEN** twee hulpverleners zonder wifi-netwerk bij elkaar in de buurt zijn
- **THEN** synchroniseren hun toestellen via Wi-Fi Aware of Bluetooth

#### Scenario: Toestel zonder Wi-Fi Aware
- **WHEN** een van beide toestellen geen Wi-Fi Aware ondersteunt
- **THEN** synchroniseren ze via Bluetooth

#### Scenario: Langer bij elkaar
- **WHEN** twee toestellen met Wi-Fi Aware en zonder gemeenschappelijk wifi-netwerk een half uur bij elkaar liggen en op één ervan een wijziging wordt gemaakt
- **THEN** komt die wijziging binnen enkele minuten op het andere toestel aan, zonder dat de inzet opnieuw is gestart

#### Scenario: Eerste poging na ontdekken
- **WHEN** twee toestellen elkaar via Wi-Fi Aware ontdekken
- **THEN** start alleen één van beide een verbinding en slaagt in de regel de eerste of tweede poging
