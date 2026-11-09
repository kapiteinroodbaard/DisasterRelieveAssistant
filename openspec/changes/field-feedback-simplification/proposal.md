# Proposal

## Why

Na de eerste proef met 2.10 gaven gebruikers aan dat de app op een paar plekken nog onrustig of onduidelijk is: de
statusregel en het sync-icoon bovenaan zeggen gestreste gebruikers niets, de grote knoppen bij "Mijn status" schreeuwen
ook als er niets gevraagd wordt, op het taak- en persoonsscherm weet niemand of en wanneer iets is opgeslagen (men drukt
op "terug" in de hoop dat dat opslaat), de coordinator denkt dat hij elke taak moet toewijzen, en het weer is onder
"Meer" onvindbaar.

## What Changes

- **Bovenbalk rustiger**: geen regel met rol en synchronisatiestatus en geen sync-icoon meer. "Delen staat uit" en
  telefoonproblemen blijven als balk; details staan op het scherm Gegevens delen (via Meer).
- **Mijn status op Nu ingeklapt**: "Ik ben in orde" en "Meer doorgeven" zijn alleen zichtbaar als de eigen melding
  verouderd is (of als de gebruiker de kaart zelf uitklapt) en klappen na antwoorden weer in.
- **Eén contactknop**: "Contact gehad" in plaats van "Gezien" en "Gebeld"; hoe het contact was maakt voor de
  coordinator niet uit. Het event blijft `person_contact` met `SEEN`; oude "Gebeld"-meldingen blijven leesbaar.
- **Zichtbaar meteen opslaan**: taak- en persoonsscherm krijgen onder de titelbalk een vaste regel "✓ Alles wordt meteen
  opgeslagen", na een wijziging "✓ Opgeslagen om 14:32". Een getypt maar niet geplaatst taakbericht gaat bij teruggaan
  niet meer stilletjes verloren: de app vraagt "Bericht plaatsen?" met Plaatsen of Weggooien.
- **Toewijzen is optioneel**: bij de coordinator staat toewijzen ingeklapt onder "Zelf iemand vragen (optioneel)".
- **Weer op Nu**: bovenaan Nu een klein weerkaartje (weer van nu, neerslag, wind, zon op en onder met icoon); aantikken
  opent het weerscherm. Weer blijft ook onder Meer staan.

Geen eventtypes, velden of het sync-protocol veranderen.

## Capabilities

### Modified Capabilities
- `app-usability`: startscherm Nu (weerkaartje, ingeklapte eigen status), bovenbalk zonder synchronisatiestatus,
  zichtbaar meteen opslaan. Deze delta bouwt voort op `ux-stress-simplification`, die eerst gearchiveerd moet worden.
- `people`: contact zonder soort.
- `task-coordination`: toewijzen optioneel en ingeklapt; niet geplaatst bericht bij teruggaan.
- `weather-info`: weer en zonstanden op het startscherm.

## Impact

- UI: `AppRoot` (bovenbalk), `NowTab`, `PersonScreen`, `TasksScreen`, `WeatherScreen` (`WeatherSummaryCard`),
  `Widgets` (`SavedLine`).
- `Repository.lastSaved` (tijdstip van de laatste eigen wijziging).
- `core/domain/Labels` en `Projector`: label "Contact gehad" voor `ContactKind.SEEN`.
