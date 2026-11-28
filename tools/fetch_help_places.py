#!/usr/bin/env python3
"""Fetch Munich police stations, hospitals, clinics, medical centres and doctors from OpenStreetMap.

Writes app/src/main/assets/help_locations.json for offline use in the app.
Only values present in OpenStreetMap are copied; missing values stay empty (never invented).
Places without a name are skipped because they can't be shown meaningfully.
Women's shelters are deliberately NOT fetched: their addresses are kept secret for safety.

Data: (c) OpenStreetMap contributors, ODbL 1.0. Run from the repo root:
    python3 tools/fetch_help_places.py
"""
import datetime
import json
import sys
import urllib.parse
import urllib.request

ENDPOINT = "https://overpass-api.de/api/interpreter"
OUT = "app/src/main/assets/help_locations.json"

QUERY = """
[out:json][timeout:180];
area["name"="München"]["boundary"="administrative"]["admin_level"="6"]->.city;
(
  nwr["amenity"="hospital"](area.city);
  nwr["healthcare"="hospital"](area.city);
  nwr["amenity"="clinic"](area.city);
  nwr["healthcare"="clinic"](area.city);
  nwr["healthcare"="centre"](area.city);
  nwr["amenity"="doctors"](area.city);
  nwr["healthcare"="doctor"](area.city);
  nwr["amenity"="police"](area.city);
);
out center tags;
""".strip()


def place_type(tags):
    if tags.get("amenity") == "police":
        return "POLICE"
    if tags.get("amenity") == "hospital" or tags.get("healthcare") == "hospital":
        return "HOSPITAL"
    if tags.get("amenity") == "clinic" or tags.get("healthcare") == "clinic":
        return "CLINIC"
    if tags.get("healthcare") == "centre":
        return "MEDICAL_CENTRE"
    if tags.get("amenity") == "doctors" or tags.get("healthcare") == "doctor":
        return "DOCTOR"
    return None


def address(tags):
    street = " ".join(p for p in (tags.get("addr:street"), tags.get("addr:housenumber")) if p)
    city = " ".join(p for p in (tags.get("addr:postcode"), tags.get("addr:city")) if p)
    return ", ".join(p for p in (street, city) if p) or None


def main():
    req = urllib.request.Request(
        ENDPOINT,
        data=urllib.parse.urlencode({"data": QUERY}).encode(),
        headers={"User-Agent": "clandestiny-data-fetch/1.0"},
    )
    with urllib.request.urlopen(req, timeout=240) as resp:
        data = json.load(resp)

    places, skipped = [], 0
    for el in data["elements"]:
        tags = el.get("tags", {})
        kind = place_type(tags)
        name = tags.get("name")
        lat = el.get("lat", el.get("center", {}).get("lat"))
        lon = el.get("lon", el.get("center", {}).get("lon"))
        if not kind or not name or lat is None or lon is None:
            skipped += 1
            continue
        places.append({
            "id": f"osm:{el['type']}/{el['id']}",
            "name": name,
            "type": kind,
            "lat": round(lat, 6),
            "lon": round(lon, 6),
            "address": address(tags),
            "phone": tags.get("phone") or tags.get("contact:phone"),
            "openingHours": tags.get("opening_hours"),
        })
    places.sort(key=lambda p: (p["type"], p["name"]))

    out = {
        "source": "OpenStreetMap via Overpass API",
        "attribution": "© OpenStreetMap contributors",
        "licence": "ODbL 1.0 (https://www.openstreetmap.org/copyright)",
        "fetched": datetime.date.today().isoformat(),
        "area": "München (city)",
        "verified": False,
        "places": places,
    }
    with open(OUT, "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, indent=1)
        f.write("\n")
    counts = {}
    for p in places:
        counts[p["type"]] = counts.get(p["type"], 0) + 1
    print(f"wrote {len(places)} places to {OUT} ({counts}); skipped {skipped} without name/type/coords")


if __name__ == "__main__":
    sys.exit(main())
