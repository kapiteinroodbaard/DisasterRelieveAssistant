#!/usr/bin/env python3
"""Genereert app/src/main/assets/weather/regions.json uit de MeteoAlarm-geocodes (design D1 van
task-requests-and-weather-alerts): per MeteoAlarm-land de feednaam, de Nederlandse naam en de regio's (EMMA_ID, naam),
zonder grenzen.

Bron (CC BY 4.0, MeteoAlarm/EUMETNET):
  https://gitlab.com/meteoalarm-pm-group/documents/-/raw/master/MeteoAlarm_Geocodes_<datum>.json

Gebruik: scripts/gen_meteo_regions.py <geocodes.json> [uitvoer]
"""
import json
import sys

# ISO-code -> (feednaam in feeds.meteoalarm.org/feeds/meteoalarm-legacy-atom-<feednaam>, Nederlandse naam)
COUNTRIES = {
    "AT": ("austria", "Oostenrijk"),
    "BA": ("bosnia-herzegovina", "Bosnië en Herzegovina"),
    "BE": ("belgium", "België"),
    "BG": ("bulgaria", "Bulgarije"),
    "CH": ("switzerland", "Zwitserland"),
    "CY": ("cyprus", "Cyprus"),
    "CZ": ("czechia", "Tsjechië"),
    "DE": ("germany", "Duitsland"),
    "DK": ("denmark", "Denemarken"),
    "EE": ("estonia", "Estland"),
    "ES": ("spain", "Spanje"),
    "FI": ("finland", "Finland"),
    "FR": ("france", "Frankrijk"),
    "GB": ("united-kingdom", "Verenigd Koninkrijk"),
    "GR": ("greece", "Griekenland"),
    "HR": ("croatia", "Kroatië"),
    "HU": ("hungary", "Hongarije"),
    "IE": ("ireland", "Ierland"),
    "IL": ("israel", "Israël"),
    "IS": ("iceland", "IJsland"),
    "IT": ("italy", "Italië"),
    "LT": ("lithuania", "Litouwen"),
    "LU": ("luxembourg", "Luxemburg"),
    "LV": ("latvia", "Letland"),
    "MD": ("moldova", "Moldavië"),
    "ME": ("montenegro", "Montenegro"),
    "MK": ("republic-of-north-macedonia", "Noord-Macedonië"),
    "MT": ("malta", "Malta"),
    "NL": ("netherlands", "Nederland"),
    "NO": ("norway", "Noorwegen"),
    "PL": ("poland", "Polen"),
    "PT": ("portugal", "Portugal"),
    "RO": ("romania", "Roemenië"),
    "RS": ("serbia", "Servië"),
    "SE": ("sweden", "Zweden"),
    "SI": ("slovenia", "Slovenië"),
    "SK": ("slovakia", "Slowakije"),
    "UA": ("ukraine", "Oekraïne"),
}


def main():
    src = sys.argv[1]
    out = sys.argv[2] if len(sys.argv) > 2 else "app/src/main/assets/weather/regions.json"
    with open(src, encoding="utf-8") as f:
        features = json.load(f)["features"]
    regions = {}
    for feat in features:
        p = feat["properties"]
        if p.get("type") != "EMMA_ID":
            continue
        regions.setdefault(p["country"], {})[p["code"]] = p["name"].strip()
    unknown = sorted(set(regions) - set(COUNTRIES))
    if unknown:
        sys.exit(f"Onbekende landen in de geocodes, vul COUNTRIES aan: {unknown}")
    countries = []
    for iso, (feed, name) in sorted(COUNTRIES.items(), key=lambda kv: kv[1][1]):
        rs = sorted(regions.get(iso, {}).items(), key=lambda kv: (kv[1].lower(), kv[0]))
        countries.append({"iso": iso, "feed": feed, "name": name, "regions": [[c, n] for c, n in rs]})
    doc = {
        "source": src.rsplit("/", 1)[-1],
        "license": "MeteoAlarm (EUMETNET), CC BY 4.0",
        "countries": countries,
    }
    with open(out, "w", encoding="utf-8") as f:
        json.dump(doc, f, ensure_ascii=False, separators=(",", ":"))
        f.write("\n")
    print(f"{out}: {len(countries)} landen, {sum(len(c['regions']) for c in countries)} regio's")


if __name__ == "__main__":
    main()
