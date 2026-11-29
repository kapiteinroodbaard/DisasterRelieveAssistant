# Proposal

## Why

Een gemeenschap is tijdelijk (een ramp, een oefening), maar er is geen manier om haar te verlaten: wie klaar is of per
ongeluk in de verkeerde gemeenschap zit, moet de app-data via Android wissen. Daarnaast vond de gebruiker drie
ruwe randen: het scherm Gemeenschap is rommelig (kopjes kleiner dan waarden), de enige coordinator ziet alleen op
Hulpverleners dat hij de enige is, en "Nu" heeft een overbodige knop "Taken bekijken".

## What Changes

- Nieuw in Instellingen: een gevarenzone met **"Gemeenschap verlaten"**, voor iedereen, ook voor de laatste
  coordinator. Na een bevestiging wist de app alles van dit toestel (gegevens, sleutels, foto's, offline kaarten,
  instellingen) en begint hij opnieuw bij het eerste scherm. Er wordt niets aan andere telefoons gemeld; wat zij al
  hebben, blijft daar staan.
- Scherm Gemeenschap: één vast patroon per instelling (kopje, waarde, knop "Wijzigen"), kopjes duidelijk groter dan de
  waarden, uitleg als `Notice`.
- "Nu": een melding "Je bent de enige coordinator" voor een coordinator als er geen andere coordinator is; een tik opent
  Hulpverleners. Hulpverleners die geen coordinator zijn zien hem niet.
- "Nu": de knop "Taken bekijken" onder "Je hebt geen taak" verdwijnt.
- Niet gewijzigd: de Bluetooth-controle voor GrapheneOS (automatisch uit) bestaat al en blijft zoals hij is.

## Capabilities

### New Capabilities

Geen.

### Modified Capabilities

- `community-identity`: nieuwe requirement "Gemeenschap verlaten".
- `app-settings` ("Instellingen per toestel", "Scherm Gemeenschap") en `app-usability` ("Startscherm Nu") zijn
  bijgewerkt in de lopende changes die ze introduceren (`simplify-helpers-and-settings`,
  `field-feedback-simplification`), omdat die nog niet gearchiveerd zijn.

## Impact

- `app`: `SettingsScreen` (gevarenzone), `CommunityScreen` (opmaak), `NowTab` (melding, knop weg),
  `DeploymentService` (stoppen vóór het wissen). Geen nieuwe eventtypes, geen wijziging in `core` of `sync`, geen
  breaking change: MINOR-bump.
