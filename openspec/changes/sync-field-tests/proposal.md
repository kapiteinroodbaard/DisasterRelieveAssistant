# Proposal

## Why

De synchronisatie is tot nu toe op echte toestellen getest met twee telefoons, steeds via één verbindingsweg tegelijk
(Wi-Fi Aware, het wifi-netwerk en Bluetooth, elk 2–3 s in beide richtingen, versie 2.6.6). In een echte inzet gaat het
anders: veel toestellen met verschillende hardware en instellingen, telefoons die uren in een zak zitten, grote foto's
en kaartpakketten, en leden die niet allemaal tegelijk updaten. Vier situaties zijn nog niet op echte toestellen
gecontroleerd:

1. Drie of meer toestellen met gemengde verbindingswegen (bijv. één alleen Bluetooth, één alleen Wi-Fi Aware).
2. Grote overdrachten (foto's, kaartpakketten) via Bluetooth, inclusief onderbreken en hervatten.
3. Synchronisatie terwijl het toestel in Doze staat (scherm lang uit, niet aan de lader).
4. Toestellen met verschillende app-versies door elkaar.

## What Changes

- **Spec**: de verwachtingen voor deze vier situaties worden eisen met scenario's in `peer-sync`, zodat de tests een
  vast criterium hebben.
- **Veldtests**: per situatie een test op echte toestellen, met meting (tijd tot aankomst, gebruikte verbindingsweg,
  fouten in logcat) en vastlegging van het resultaat in `tasks.md`.
- **Fixes**: blijkt een situatie niet aan de spec te voldoen, dan volgt een fix binnen deze change (met eigen
  design-beslissing) of een aparte change als het om een groter ontwerp gaat.

## Capabilities

### New Capabilities
<!-- geen -->

### Modified Capabilities
- `peer-sync`: eisen voor gemengde verbindingswegen, grote overdrachten via Bluetooth, synchronisatie in Doze en
  samenwerking tussen app-versies.

## Impact

- **Code**: geen, tenzij een test een fout aan het licht brengt.
- **Benodigd**: minstens drie echte Android-toestellen, waarvan bij voorkeur één zonder Wi-Fi Aware; emulators kunnen
  onderling niet via LAN, Aware of Bluetooth synchroniseren.
