# Proposal

## Why

Bij een ramp vallen stroom, internet en telefonie vaak weg. Informatie over de toestand van leden van de gemeenschap komt dan versnipperd en traag binnen bij losse personen, niemand houdt het overzicht en hulpverleners werken zonder prioriteiten langs elkaar heen. Dat kost tijd en mogelijk levens. Een gemeenschap (~150 leden, tot ~40 vrijwillige hulpverleners) heeft een app nodig die zonder internet en zonder server een gedeeld beeld opbouwt, zodat een coordinator prioriteiten kan stellen en werk kan verdelen.

## What Changes

Nieuwe, greenfield Android-app (FOSS, publiceerbaar op F-Droid, zonder Google Play Services en zonder eigen server/VPS):

- Cryptografische identiteit per gebruiker; een community met beheerders en reddingswerkers; toetreden via uitnodiging in persoon (QR) door elk lid.
- Peer-to-peer synchronisatie van alle communitydata via lokaal wifi (bv. de router op een centrale locatie), Wi-Fi Aware en Bluetooth, met een begrensd aantal gelijktijdige verbindingen en store-and-forward (een telefoon die tussen locaties reist neemt data mee).
- De app zelf (APK) delen met toestellen zonder internet via lokaal wifi (bestaand netwerk of een eigen wifi-netwerk van de telefoon).
- Offline OpenStreetMap-kaart en adreszoekfunctie als "kaartpakket" dat vóór de ramp door één persoon gedownload wordt en daarna tussen peers synct (ook via Bluetooth).
- Huizen van leden op de kaart met velddienstgroep, veiligheidsstatus, laatste contact, hulpvragen en hulpaanbod; personen per huis met gezondheidsstatus.
- Gedeelde kaartmarkeringen (weg afgesloten, brand, brug ingestort, ...) en foto's gepind op de kaart.
- Takencoördinatie: automatische "status opnemen"-taken, hulpvragen en communitytaken; prioriteit en maximum aantal hulpverleners door de coordinator; aanmelden, WIP-limiet van 2, statusupdates opvragen en taakupdates.
- Live locatie van hulpverleners op de kaart, met zichtbare veroudering.
- Weerbericht (Open-Meteo), weerswaarschuwingen (MeteoAlarm) en zonsopgang/-ondergang, opgehaald door een toestel dat even internet heeft en daarna gedeeld via sync.

Buiten scope: privé- en groepschat; synchronisatie via internet; import uit de ledenadministratie; sleutelrotatie bij verloren toestellen.

## Capabilities

### New Capabilities
- `community-identity`: cryptografische identiteit, community aanmaken, rollen, toetreden via uitnodigingsketen en intrekken van leden.
- `peer-sync`: replicatie van alle communitydata tussen toestellen via LAN, Wi-Fi Aware en Bluetooth, met prioritering en hervatbare overdracht van grote bestanden.
- `app-distribution`: de app-installatie offline doorgeven aan een ander toestel.
- `offline-map`: kaartpakket (kaarttegels + adresindex) downloaden, synchroniseren, tonen en adressen zoeken.
- `households`: huizen en personen van leden van de gemeenschap met hun statussen, velddienstgroep en detectie van dubbele invoer.
- `map-markers`: gedeelde kaartmarkeringen en op de kaart gepinde foto's.
- `task-coordination`: taken, prioritering, aanmelden, WIP-limiet, overboeking, statusupdate-verzoeken en taakupdates.
- `location-sharing`: periodiek delen en tonen van de locatie van hulpverleners met indicatie van veroudering.
- `weather-info`: weersverwachting, waarschuwingen en zonstanden ophalen en delen.

### Modified Capabilities
<!-- Geen: greenfield project. -->

## Impact

- Nieuw Android-project (Kotlin), minimaal Android 10.
- Afhankelijkheden uitsluitend FOSS (o.a. MapLibre Native voor de kaart, een versleutelde lokale database); geen Google Play Services, Firebase of andere propriëtaire SDK's.
- Externe diensten, alleen wanneer een toestel toevallig internet heeft en zonder API-key: Protomaps (kaarttegels), Overpass API (adressen), Open-Meteo (weer), MeteoAlarm (waarschuwingen).
- De app wordt uitgebracht onder GPL-3.0-or-later: gangbaar op F-Droid, houdt afgeleide versies open en is verenigbaar met de Apache 2.0- en BSD-afhankelijkheden.
- Licentieverplichtingen: OSM/ODbL-bronvermelding, CC BY 4.0-vermelding voor MeteoAlarm.
- Gevoelige persoonsgegevens (gezondheid, adressen) worden versleuteld opgeslagen op de toestellen van leden.
