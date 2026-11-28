#!/usr/bin/env python3
"""Fetch police, hospital and clinic/medical-centre locations from OpenStreetMap for each place.

Writes app/src/main/assets/help_locations_<CODE>.json per place, for offline use in the app.
Only values present in OpenStreetMap are copied; missing values stay empty (never invented).
Places without a name are skipped because they can't be shown meaningfully.
Doctors' practices are not fetched. Dental and veterinary places are excluded (by tags, plus the
obvious name words in DENTAL_VET_NAMES). Duplicates are not merged.
"name" keeps the local script; "nameEn" is OpenStreetMap's name:en when it differs.
Women's shelters are deliberately NOT fetched: their addresses are kept secret for safety.

Uses a 15 km radius around each place's anchor city centre rather than an administrative
boundary lookup: boundary tagging conventions vary too much by country (and some cities, like
Mumbai, have no clean municipal-corporation boundary relation in OpenStreetMap at all), so a
uniform radius search is the one approach that works the same way everywhere.

Data: (c) OpenStreetMap contributors, ODbL 1.0. Run from the repo root:
    python3 tools/fetch_help_places.py
"""
import datetime
import json
import re
import sys
import time
import urllib.parse
import urllib.request

ENDPOINT = "https://overpass-api.de/api/interpreter"
RADIUS_M = 15_000

# Matches region/Region.kt: code -> (display area, anchor lat, anchor lon).
PLACES = {
    "DE": ("München (city)", 48.1374, 11.5755),
    "NL": ("Amsterdam (city)", 52.3676, 4.9041),
    "IN": ("Mumbai (city)", 19.0760, 72.8777),
    "KR": ("Seoul (city)", 37.5665, 126.9780),
    "US-IL": ("Chicago (city)", 41.8781, -87.6298),
}


def query_for(lat, lon):
    return f"""
[out:json][timeout:180];
(
  nwr["amenity"="hospital"](around:{RADIUS_M},{lat},{lon});
  nwr["healthcare"="hospital"](around:{RADIUS_M},{lat},{lon});
  nwr["amenity"="clinic"](around:{RADIUS_M},{lat},{lon});
  nwr["healthcare"="clinic"](around:{RADIUS_M},{lat},{lon});
  nwr["healthcare"="centre"](around:{RADIUS_M},{lat},{lon});
  nwr["amenity"="police"](around:{RADIUS_M},{lat},{lon});
);
out center tags;
""".strip()


def place_type(tags):
    if tags.get("amenity") == "police":
        return "POLICE"
    if tags.get("amenity") == "hospital" or tags.get("healthcare") == "hospital":
        return "HOSPITAL"
    if tags.get("amenity") == "clinic" or tags.get("healthcare") in ("clinic", "centre"):
        return "CLINIC"  # clinics include medical centres
    return None


DENTAL_VET_TAGS = re.compile(r"dent|orthodont|oral_surgery|maxillofacial|veterin", re.I)
DENTAL_VET_NAMES = re.compile(
    r"dental|dentist|zahn|tandarts|tandheelk|치과|veterin|tierarzt|tierklinik|dierenarts|dierenkliniek"
    r"|animal hospital|animal clinic|pet hospital|pet clinic|동물병원",
    re.I,
)


def is_dental_or_vet(tags):
    if tags.get("amenity") in ("dentist", "veterinary") or tags.get("healthcare") in ("dentist", "veterinary"):
        return True
    for key in ("healthcare:speciality", "speciality", "medical_specialty"):
        if DENTAL_VET_TAGS.search(tags.get(key, "")):
            return True
    names = " ".join(v for k, v in tags.items() if k == "name" or k.startswith("name:"))
    return bool(DENTAL_VET_NAMES.search(names))


def address(tags):
    street = " ".join(p for p in (tags.get("addr:street"), tags.get("addr:housenumber")) if p)
    city = " ".join(p for p in (tags.get("addr:postcode"), tags.get("addr:city")) if p)
    return ", ".join(p for p in (street, city) if p) or None


def fetch_place(code, area, lat, lon):
    req = urllib.request.Request(
        ENDPOINT,
        data=urllib.parse.urlencode({"data": query_for(lat, lon)}).encode(),
        headers={"User-Agent": "veila-data-fetch/1.0"},
    )
    with urllib.request.urlopen(req, timeout=240) as resp:
        data = json.load(resp)

    places, skipped, dental_vet = [], 0, 0
    for el in data["elements"]:
        tags = el.get("tags", {})
        kind = place_type(tags)
        name = tags.get("name")
        plat = el.get("lat", el.get("center", {}).get("lat"))
        plon = el.get("lon", el.get("center", {}).get("lon"))
        if not kind or not name or plat is None or plon is None:
            skipped += 1
            continue
        if is_dental_or_vet(tags):
            dental_vet += 1
            continue
        name_en = tags.get("name:en")
        places.append({
            "name": name,
            "nameEn": name_en if name_en and name_en != name else None,
            "type": kind,
            "lat": round(plat, 6),
            "lon": round(plon, 6),
            "address": address(tags),
            "phone": tags.get("phone") or tags.get("contact:phone"),
            "openingHours": tags.get("opening_hours"),
            "sourceId": f"{el['type']}/{el['id']}",
        })
    places.sort(key=lambda p: (p["type"], p["name"]))

    out = {
        "source": "OpenStreetMap via Overpass API",
        "attribution": "© OpenStreetMap contributors",
        "licence": "ODbL 1.0 (https://www.openstreetmap.org/copyright)",
        "fetched": datetime.date.today().isoformat(),
        "area": area,
        "verified": False,
        "places": places,
    }
    out_path = f"app/src/main/assets/help_locations_{code}.json"
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, indent=1)
        f.write("\n")
    counts = {}
    for p in places:
        counts[p["type"]] = counts.get(p["type"], 0) + 1
    print(f"{code}: wrote {len(places)} places to {out_path} ({counts}); skipped {skipped} without name/type/coords, {dental_vet} dental/vet")


def main():
    for i, (code, (area, lat, lon)) in enumerate(PLACES.items()):
        if i:
            time.sleep(10)  # be polite to the public Overpass server
        for attempt in range(5):
            try:
                fetch_place(code, area, lat, lon)
                break
            except Exception as e:  # Overpass often answers 429/502/504 under load
                print(f"  {code}: overpass error ({e}), retrying", file=sys.stderr)
                time.sleep(20 * (attempt + 1))
        else:
            raise SystemExit(f"{code}: Overpass failed 5 times")


if __name__ == "__main__":
    sys.exit(main())
