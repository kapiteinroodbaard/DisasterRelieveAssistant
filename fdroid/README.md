# Indienen bij F-Droid

`org.disasterrelieveassistant.yml` is het metadata-bestand voor
[fdroiddata](https://gitlab.com/fdroid/fdroiddata) (`metadata/org.disasterrelieveassistant.yml`). Het hoort niet bij
de build; het staat hier zodat het klaarligt.

F-Droid vraagt dat een app minstens 3 maanden in ontwikkeling is. De eerste commit is van 27 oktober 2026, dus
indienen kan vanaf eind januari 2027.

## Voor het indienen

Laatste release uitbrengen en publiceren (`scripts/release.sh`, changelogs, commit, `scripts/publish.sh`).
`publish.sh` zet versie, versionCode en de getagde commit vanzelf in de yml (`scripts/fdroid_metadata.py`) en commit
dat. Na opname in F-Droid is dit bestand niet meer nodig: F-Droid ziet nieuwe tags zelf (`AutoUpdateMode`).

## Indienen

```bash
glab repo fork fdroid/fdroiddata --clone
cd fdroiddata
git checkout -b org.disasterrelieveassistant
cp ../DisasterRelieveAssistant/fdroid/org.disasterrelieveassistant.yml metadata/
fdroid rewritemeta org.disasterrelieveassistant
fdroid lint org.disasterrelieveassistant
git add metadata/org.disasterrelieveassistant.yml
git commit -m "New app: Rampenhulp"
git push -u origin org.disasterrelieveassistant
```

Wacht tot de CI-pipeline in de fork groen is (die bouwt de app en vergelijkt met de APK uit de GitHub-release), en open
dan de merge request naar `fdroid/fdroiddata` met het sjabloon "App inclusion".

## Tekst voor de merge request

> Rampenhulp ("disaster relief") lets a community (church, neighbourhood, club) keep a shared picture during a
> disaster without internet, power or a server: people and their status, requests and tasks, announcements, an
> offline map and weather. Phones sync peer-to-peer over Wi-Fi, Wi-Fi Aware and Bluetooth. The UI is Dutch.
>
> - License GPL-3.0-or-later, no proprietary dependencies (no Play Services/Firebase).
> - Reproducible build, developer-signed APK published via `Binaries` + `AllowedAPKSigningKeys`. Verified locally:
>   a clean clone built without signing is byte-identical to the signed release once the signature block is removed.
> - Network use (only when internet is available, no accounts or API keys): map tiles from build.protomaps.com,
>   addresses from the Overpass API, place search via Nominatim, weather from Open-Meteo and warnings from
>   MeteoAlarm feeds. Weather requests use the community location set by the coordinator (only if none is set, the
>   user's own last position).
> - The app can share its own APK with nearby phones over a local Wi-Fi network (no internet), so communities can
>   install it during a disaster.
