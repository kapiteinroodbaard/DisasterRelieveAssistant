# Design

## Context

`Repository` is een singleton met lazy geopende SQLCipher-database, `FileBlobStore` (`filesDir/blobs`), offline kaarten
(`filesDir/map`), sleutels in `KeyVault` en voorkeuren in meerdere `SharedPreferences` (`identity`, `vault`, `settings`,
`weather_alerts`). `MainActivity` toont `OnboardingScreen` zolang `repo.credentials` null is. `DeploymentService` draait
als voorgrondsdienst met open verbindingen. Het scherm Gemeenschap gebruikt `SectionTitle` (`titleSmall`) boven waarden
in `bodyLarge`; de melding "enige coordinator" staat al op `MembersScreen` (`state.admins.size == 1`).

## Goals / Non-Goals

**Goals:**
- Verlaten laat niets van de gemeenschap op het toestel achter.
- Eén herbruikbaar instellingspatroon voor het scherm Gemeenschap.

**Non-Goals:**
- Anderen informeren over het vertrek, of de laatste coordinator tegenhouden (gemeenschap is tijdelijk).
- Wijzigingen aan de Bluetooth-controle voor GrapheneOS.

## Decisions

**D1 — Verlaten via `ActivityManager.clearApplicationUserData()`.** Eerst `DeploymentService` stoppen, dan alle
app-data laten wissen door Android. Dit wist database, bestanden, voorkeuren én Keystore-sleutels in één keer en beëindigt
het proces; bij de volgende start is er geen identiteit en geen gemeenschap, dus onboarding.
*Alternatief:* zelf bestanden en voorkeuren wissen en de singleton opnieuw opbouwen. Afgewezen: open database, lazy
velden en lopende coroutines maken een volledige reset in hetzelfde proces foutgevoelig, en elke nieuwe opslagplek zou
vergeten kunnen worden. *Gevolg:* het proces wordt gestopt; de app sluit en de gebruiker opent hem opnieuw. De bevestiging
zegt dat.

**D2 — Ook de identiteit verdwijnt.** Volgt uit D1 en past bij "alles van dit toestel weg". Opnieuw toetreden vraagt een
nieuwe uitnodiging, wat bij een tijdelijke gemeenschap geen bezwaar is.

**D3 — Geen event.** Er komt geen `member_left`; de gebruiker koos dat expliciet. Geen wijziging in `core`/`sync`.

**D4 — Gevarenzone in Instellingen, niet op Gemeenschap.** Gemeenschap is alleen voor coordinatoren; verlaten is voor
iedereen. Het wissen van data voor de hele gemeenschap blijft op Gemeenschap. Dezelfde rode kaartstijl als de bestaande
`DangerZone`, met een eigen bevestigingsdialoog (de enige blokkerende dialoog op dat moment).

**D5 — `SettingRow`-patroon op Gemeenschap.** Per instelling: kopje in `titleMedium` (groter dan de waarde), waarde in
`bodyLarge`, één `OutlinedButton` "Wijzigen" van 48 dp; uitleg als `Notice`. Hoofdkwartier toont naam en adres als
waarde; "Toon op kaart" en "Weghalen" verhuizen naar het bewerken. De takenlimiet wordt een waarde ("2 taken tegelijk")
met "Wijzigen" dat de bestaande keuzelijst opent.

**D6 — Melding enige coordinator op Nu.** Voorwaarde `isAdmin && state.admins.size == 1`, gelijk aan `MembersScreen`.
Als `Notice(WARNING)`-kaart bovenaan onder de weerswaarschuwingen, klikbaar naar `Screen.Members`.

## Risks / Trade-offs

- [Proces wordt gestopt na het wissen, de app "verdwijnt"] → de bevestiging zegt "De app sluit; open hem opnieuw om
  een gemeenschap te maken of toe te treden".
- [Per ongeluk verlaten] → bevestigingsdialoog met rode knop "Verlaten" en de zin dat het niet ongedaan kan worden.
- [Na verlaten blijft de laatste locatie zichtbaar bij anderen] → geaccepteerd; die wordt na 5 minuten grijs.
- [Archiefvolgorde] → deze change pas archiveren na `simplify-helpers-and-settings` en `field-feedback-simplification`,
  die `app-settings` en `app-usability` introduceren.
