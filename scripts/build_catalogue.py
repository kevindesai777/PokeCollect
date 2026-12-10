#!/usr/bin/env python3
"""Build the bundled card catalogue (set challenges) from TCGdex's card database.

Run by hand when the dataset changes, then commit the output and the version ID list:

    python3 -I scripts/build_catalogue.py              # checkout, dump, build, check
    python3 -I scripts/build_catalogue.py --reuse-dump # skip the checkout and dump if the raw file exists

1. Dump: a sparse checkout of tcgdex/cards-database at TCGDEX_SHA (under the gitignored build/),
   loaded by scripts/dump_tcgdex.mts through tsx into one raw JSON file.
2. Build: raw JSON -> shared/src/commonMain/composeResources/files/catalogue/
   index.json (catalogue version, eras, sets with their totals) plus one <set id>.json per set.
3. Checks (any failure stops the build before anything is written): values the script doesn't
   know, master totals against published counts, every card has a version, and no version ID
   disappears (scripts/catalogue/version-ids.txt, committed) unless it's listed with a reason in
   scripts/catalogue/removed-version-ids.txt.

Facts only: no attack or flavour text, no prices, no image or logo URLs (they follow from the
IDs: assets.tcgdex.net/en/{serie}/{set}/{number}/low.webp, with each set's serie in index.json).

Data: TCGdex (https://github.com/tcgdex/cards-database), MIT. Card names are trademarks of
Nintendo / Creatures Inc. / GAME FREAK inc. / The Pokémon Company.
"""

import argparse
import collections
import json
import re
import subprocess
import sys
import time
import zipfile
from io import BytesIO
from pathlib import Path

# Pin the source so every build is identical. Bump deliberately, then run the checks.
TCGDEX_REPO = "https://github.com/tcgdex/cards-database.git"
TCGDEX_SHA = "f4c5c759a18d154fba6de71d96c49a56eac73602"  # 2026-11-24
# Our own build number: bump when the rules below change the output for the same TCGdex commit.
BUILD = 7
TSX = "tsx@4.23.15"

ROOT = Path(__file__).resolve().parent.parent
CHECKOUT = ROOT / "build/tcgdex/cards-database"
RAW = ROOT / f"build/tcgdex/raw/tcgdex-{TCGDEX_SHA[:7]}.json"
OUT = ROOT / "shared/src/commonMain/composeResources/files/catalogue"
IDS = ROOT / "scripts/catalogue/version-ids.txt"
REMOVED = ROOT / "scripts/catalogue/removed-version-ids.txt"

# TCGdex's serie folders to load, and only what the dump needs from the repo.
SERIE_FOLDERS = ["Sword & Shield", "Scarlet & Violet", "Mega Evolution", "McDonald's Collection"]
SPARSE = ["/interfaces.d.ts", "/LICENSE"] + [p for f in SERIE_FOLDERS for p in (f"/data/{f}.ts", f"/data/{f}/")]

# ---- Scope (release 1) -------------------------------------------------------------------------

# Eras, oldest first. TCGdex serie ID -> our era.
ERAS = ["swsh", "sv", "me"]
# McDonald's sets join the era their ID names. 2011-2019 and 2026 come later.
MCDONALDS = {"2021swsh": "swsh", "2022swsh": "swsh", "2023sv": "sv", "2024sv": "sv"}
# How many digits each McDonald's year prints (Bulbapedia's set lists, checked 2026-12-03):
# "1/25" and "1/15" until 2022, "001/015" from 2023. A new year needs its entry.
MCDONALDS_DIGITS = {"2021swsh": 1, "2022swsh": 1, "2023sv": 3, "2024sv": 3}
# In the serie folders but not in the catalogue: a deck product and an oddity.
LEFT_OUT = {"mfb": "My First Battle (a deck product)", "fut2020": "Pokémon Futsal 2020 (an oddity)"}

MAIN = re.compile(r"^(swsh|sv|me)\d+$")
SPECIAL = {"swsh3.5", "swsh4.5", "cel25", "swsh10.5", "swsh12.5", "sv03.5", "sv04.5", "sv06.5", "sv08.5",
           "sv10.5b", "sv10.5w", "me02.5", "30th"}
PROMO = {"swshp", "svp", "mep"}
ENERGY = {"sve", "mee"}
# TCGdex stores these as sets of their own; the app shows them as a switchable part of the parent.
SUBSET_PARENTS = {
    "swsh4.5sv": "swsh4.5", "cel25cc": "cel25", "swsh9tg": "swsh9", "swsh10tg": "swsh10", "swsh11tg": "swsh11",
    "swsh12tg": "swsh12", "swsh12.5gg": "swsh12.5", "30th-c": "30th",
}
# Cards TCGdex files under one set that come out of another set's packs ("if a card can be pulled
# from a pack then it belongs to the set", Kevin, 2026-12-03). They count toward the set whose
# packs they're in, and keep their TCGdex ID, so version IDs and image URLs don't change.
PACK_SET = {
    # 30th Celebration's energies, one per pack, printed with the 30th anniversary stamp.
    **{f"mee-{n:03d}": "30th" for n in range(9, 17)},
}
# Subsets TCGdex doesn't have: cards of a set that collectors chase apart from it, so a person can
# switch them off like a Trainer Gallery (Kevin, 2026-12-10). The cards keep their TCGdex ID (the
# set they're filed from), so version IDs and image URLs don't change. Listed in the order shown.
OWN_SUBSETS = {
    # 30th Celebration's R, G and B Mews, the set's hardest pulls.
    "30th-rgb": {"parent": "30th", "name": "30th Celebration RGB Mews", "cards": ["30th-R", "30th-G", "30th-B"]},
}
# Where TCGdex's variants are wrong, each checked against a source: card ID -> (TCGdex's version
# keys today, the variants to use). The build fails when TCGdex's entry changes, so a fix made
# upstream (by hand: TCGdex takes no AI-assisted data) shows up and this entry can go.
VARIANT_FIXES = {
    # McDonald's 2022: one holo per Happy Meal pack, and only Rowlet, Gossifleur, Growlithe, Victini,
    # Pikachu and Smeargle came in holo (Bulbapedia, checked 2026-12-03). TCGdex has all 15 as holo.
    **{f"2022swsh-{n}": (["holo"], [{"type": "normal"}]) for n in (1, 6, 8, 9, 10, 11, 12, 13, 14)},
    # Brilliant Stars Trainer Gallery: no gallery card has a reverse (the other 28 here, and every TG
    # of Astral Radiance, Lost Origin and Silver Tempest, are holo only). These two share their
    # TCGplayer product with the main-set card (BRS 129, 141), sold as Normal and Reverse Holofoil,
    # which is likely where the reverse came from (TCGdex f1426e5f, 2026-07-05). Checked 2026-12-03.
    **{f"swsh9tg-TG{n}": (["holo", "reverse"], [{"type": "holo"}]) for n in (24, 26)},
}
# Search aliases. 2024sv is the US Happy Meal of January 2025, "Dragon Discovery".
ALIASES = {"2024sv": ["2025", "Dragon Discovery"]}

# ---- Card fields -------------------------------------------------------------------------------

# TCGdex's rarities -> ours (capitalisation normalised). "None" means the card has no rarity.
RARITIES = {
    "Common": "Common", "Uncommon": "Uncommon", "Rare": "Rare", "Holo Rare": "Holo Rare",
    "Holo Rare V": "Holo Rare V", "Holo Rare VMAX": "Holo Rare VMAX", "Holo Rare VSTAR": "Holo Rare VSTAR",
    "Double rare": "Double Rare", "Ultra Rare": "Ultra Rare", "Illustration rare": "Illustration Rare",
    "Special illustration rare": "Special Illustration Rare", "Hyper rare": "Hyper Rare",
    "Secret Rare": "Secret Rare", "ACE SPEC Rare": "ACE SPEC Rare", "Amazing Rare": "Amazing Rare",
    "Radiant Rare": "Radiant Rare", "Shiny rare": "Shiny Rare", "Shiny rare V": "Shiny Rare V",
    "Shiny rare VMAX": "Shiny Rare VMAX", "Shiny Ultra Rare": "Shiny Ultra Rare",
    "Classic Collection": "Classic Collection", "Full Art Trainer": "Full Art Trainer",
    "Black White Rare": "Black White Rare", "Mega Hyper Rare": "Mega Hyper Rare",
    "Mega Attack Rare": "Mega Attack Rare", "Pikachu Rare": "Pikachu Rare", "RGB Rare": "RGB Rare",
    "Futuristic Rare": "Futuristic Rare", "Promo": "Promo", "None": None,
}
CATEGORIES = {"Pokemon": "pokemon", "Trainer": "trainer", "Energy": "energy"}
TYPES = {t: t.lower() for t in
         ["Grass", "Fire", "Water", "Lightning", "Psychic", "Fighting", "Darkness", "Metal", "Fairy", "Dragon", "Colorless"]}
TRAINER_TYPES = {"Supporter": "supporter", "Item": "item", "Tool": "tool", "Stadium": "stadium"}
ENERGY_TYPES = {"Normal": "basic", "Special": "special"}
SUFFIXES = {"ex", "EX", "V", "GX", "SP", "Legend", "Prime"}

# ---- Versions ----------------------------------------------------------------------------------
# Release 1 emits only pack prints: standard size, no promo stamps, no foils from outside packs.
# Every value TCGdex uses must be in one of these lists; anything else stops the build.

PACK_TYPES = {"normal", "holo", "reverse"}
OTHER_TYPES = {"metal": "metal cards (premium collections)", "lenticular": "lenticular jumbo cards"}
# Pattern reverses from packs: each is its own kind (and later a switch).
PATTERN_FOILS = {"pokeball", "masterball", "energy", "duskball", "loveball", "friendball", "quickball", "team-rocket"}
# The finish of a card's one print (rainbow and gold secret rares): part of the key, not the kind.
FINISH_FOILS = {"rainbow", "gold"}
# Not from packs.
OTHER_FOILS = {
    "cosmos": "blister and box holos", "galaxy": "a second holo beside the pack holo",
    "tinsel": "a second holo beside the pack print", "cracked-ice": "theme deck holos",
    "league": "League promos", "player-reward": "Play! Pokémon prizes",
}
# Basic energies come one per booster pack, in a finish that depends on the expansion: cosmos from
# 151, tinsel from Black Bolt and White Flare (Kevin, 2026-12-03). Pack prints in energy sets only;
# cracked ice energies are a box exclusive.
ENERGY_PACK_FOILS = {"cosmos", "tinsel"}
# Pokémon GO's peel-off Ditto stickers, a reverse-holo print from packs.
PACK_SUBTYPES = {"peelable-ditto"}
# Every stamp in these eras is a promo stamp, so a stamped print is left out ...
PROMO_STAMPS = {
    "set-logo", "staff", "pre-release", "player-rewards-program", "professor-program", "pokemon-center",
    "gamestop", "eb-games", "snowflake", "trick-or-trade", "horizons", "gym-challenge", "thank-you",
    "regional-championships", "national-championships", "international-championship-europe",
    "international-championship-latin-america", "international-championship-north-america",
    "worlds-2022", "worlds-2023", "worlds-2024", "worlds-2025", "champion", "finalist", "semi-finalist",
    "quarter-finalist", "top-eight", "top-sixteen", "top-thirty-two", "winner", "judge",
    "poke-ball-league", "great-ball-league", "ultra-ball-league", "master-ball-league",
    "illustration-contest-2022", "illustration-contest-2024", "pokemon-day", "30th-pokeday", "asia-promo",
    "asia-2023-24", "pokemon-together", "rain-city", "fossil-museum", "ace-trainer", "game-on",
    "jesse-parker", "sakuya-ota", "gabriel-fernandez", "shao-tong-yen", "liao-fu-guan",
    "jose-cruz-galindo-resendiz", "25th-celebration", "30th-anniversary",
}
# Copies of a promo for staff, judges and placings, left out when the promo has another print.
PROMO_COPY_STAMPS = {"staff", "judge", "champion", "finalist", "semi-finalist", "quarter-finalist", "top-eight",
                     "top-sixteen", "top-thirty-two"}
# ... except where a stamp is the base print. It is left out of the version key: it tells nothing
# apart inside its set.
BASE_STAMPS = {
    "30th": "30th-anniversary",    # every card of 30th Celebration (the three RGB Mews are unstamped)
    "30th-c": "30th-anniversary",  # its Classic Collection
    "mee": "30th-anniversary",     # MEE 009-016 are 30th Celebration's energies, printed only stamped
    "2021swsh": "25th-celebration",  # McDonald's 25th anniversary: every card, holo and non-holo
    "cel25cc": "25th-celebration",   # Celebrations' Classic Collection (TCGdex marks 2 of 25)
}

# A card with both an unstamped non-holo and an unstamped holo print came out of packs in one of
# them; the other is a deck or collection print. Which, by era and rarity.
PACK_FINISH_BY_RARITY = {
    ("swsh", "Common"): "normal", ("swsh", "Uncommon"): "normal", ("swsh", "Rare"): "normal",
    ("swsh", "Holo Rare"): "holo",
    ("sv", "Common"): "normal", ("sv", "Uncommon"): "normal", ("sv", "Rare"): "holo",
    ("me", "Common"): "normal", ("me", "Uncommon"): "normal", ("me", "Rare"): "holo",
}

# Master totals published by collector sites (docs/research/master-sets/plan.md, section 3).
PUBLISHED = {
    "sv03.5": [(360, "TCG Watchtower")], "sv08": [(417, "TCG Watchtower")],
    "sv08.5": [(447, "TCG Watchtower")], "sv10": [(409, "TCG Watchtower")],
    "sv10.5b": [(404, "TCG Watchtower")], "me01": [(310, "TCG Watchtower")],
    "me02": [(214, "TCG Watchtower")], "me03": [(203, "PokeCottage")],
    "swsh9": [(340, "PokeCottage")],
}
# Sites disagree on these: print the comparison, never fail.
DISPUTED = {
    "me02.5": [(613, "TCG Watchtower"), (512, "other sites")],
    "30th": [(199, "TCG Watchtower: with MEE 009-016"), (190, "Limitless")],
}

# Order of kinds inside a card and in the totals.
KIND_ORDER = ["normal", "holo", "reverse", "reverse-pokeball", "reverse-masterball", "reverse-energy"]


class Problems:
    """Collects everything wrong, so one run lists every card a person has to look at."""

    def __init__(self):
        self.items = collections.defaultdict(list)

    def add(self, what, card):
        self.items[what].append(card)

    def exit_if_any(self, stage):
        if not self.items:
            return
        print(f"\nFAILED ({stage}):", file=sys.stderr)
        for what, cards in sorted(self.items.items()):
            print(f"  {what}: {len(cards)}", file=sys.stderr)
            for c in cards[:40]:
                print(f"    {c}", file=sys.stderr)
            if len(cards) > 40:
                print(f"    ... and {len(cards) - 40} more", file=sys.stderr)
        sys.exit(1)


# ---- Step 1: checkout and dump -----------------------------------------------------------------

def git(*args, cwd=CHECKOUT):
    return subprocess.run(["git", *args], cwd=cwd, check=True, capture_output=True, text=True).stdout.strip()


def checkout():
    if not (CHECKOUT / ".git").exists():
        CHECKOUT.parent.mkdir(parents=True, exist_ok=True)
        git("clone", "--filter=blob:none", "--no-checkout", "--sparse", TCGDEX_REPO, str(CHECKOUT), cwd=ROOT)
    git("sparse-checkout", "set", "--no-cone", *SPARSE)
    if git("rev-parse", "HEAD") != TCGDEX_SHA:
        try:
            git("cat-file", "-e", f"{TCGDEX_SHA}^{{commit}}")
        except subprocess.CalledProcessError:
            git("fetch", "--filter=blob:none", "origin", TCGDEX_SHA)
        git("checkout", "--quiet", "--detach", TCGDEX_SHA)
    head = git("rev-parse", "HEAD")
    if head != TCGDEX_SHA:
        sys.exit(f"checkout is at {head}, expected {TCGDEX_SHA}")


def dump():
    RAW.parent.mkdir(parents=True, exist_ok=True)
    cmd = ["npx", "--yes", TSX, str(ROOT / "scripts/dump_tcgdex.mts"), str(CHECKOUT), str(RAW), *SERIE_FOLDERS]
    subprocess.run(cmd, cwd=ROOT, check=True)


# ---- Step 2: build -----------------------------------------------------------------------------

def variant_list(card):
    """TCGdex's two variant shapes as one list. The object shape's defaults are its compiler's."""
    v = card.get("variants")
    if isinstance(v, list):
        return v
    v = v or {}
    out = []
    if v.get("normal", True):
        out.append({"type": "normal"})
    if v.get("reverse", False):
        out.append({"type": "reverse"})
    if v.get("holo", False):
        out.append({"type": "holo"})
    if v.get("firstEdition") or v.get("wPromo") or v.get("jumbo") or v.get("preRelease"):
        out.append({"type": "unknown-object-variant"})
    return out


def version_key(variant, base_stamp):
    """The canonical key: type, foil, subtype, stamps (sorted), size. Never TCGdex's array order."""
    key = variant["type"]
    if variant.get("foil"):
        key += "-" + variant["foil"]
    if variant.get("subtype"):
        key += "+" + variant["subtype"]
    for stamp in sorted(set(variant.get("stamp") or []) - {base_stamp}):
        key += "+" + stamp
    if variant.get("size") not in (None, "standard"):
        key += "+" + variant["size"]
    return key


def version_kind(variant):
    """What the version counts as: normal, holo, reverse, or a pattern reverse."""
    kind = variant["type"]
    if variant.get("foil") in PATTERN_FOILS:
        kind += "-" + variant["foil"]
    if variant.get("subtype"):
        kind += "-" + variant["subtype"]
    return kind


def check_known(variant, ref, problems):
    if variant["type"] not in PACK_TYPES and variant["type"] not in OTHER_TYPES:
        problems.add(f"unknown variant type {variant['type']!r}", ref)
    foil = variant.get("foil")
    if foil and foil not in PATTERN_FOILS | FINISH_FOILS | set(OTHER_FOILS):
        problems.add(f"unknown foil {foil!r}", ref)
    if variant.get("subtype") and variant["subtype"] not in PACK_SUBTYPES:
        problems.add(f"unknown subtype {variant['subtype']!r}", ref)
    if variant.get("size") not in (None, "standard", "jumbo"):
        problems.add(f"unknown size {variant['size']!r}", ref)
    for stamp in variant.get("stamp") or []:
        if stamp not in PROMO_STAMPS:
            problems.add(f"unknown stamp {stamp!r}", ref)
    unknown = set(variant) - {"type", "foil", "subtype", "size", "stamp", "languages", "thirdParty"}
    if unknown:
        problems.add(f"unknown variant fields {sorted(unknown)}", ref)


def standard_english(variant):
    langs = variant.get("languages")
    return (not langs or "en" in langs) and variant.get("size") in (None, "standard")


def pack_prints(card, set_info, problems, notes):
    """The card's versions in release 1, as {key: kind}."""
    ref = f"{set_info['id']}-{card['localId']} {card['name']['en']}"
    variants = variant_list(card)
    for variant in variants:
        check_known(variant, ref, problems)

    if set_info["kind"] == "promo":
        # No promo comes from packs. A promo's versions are its least-stamped standard prints, after
        # its staff and placement copies: the prerelease set-logo stamp stays when it's the only print.
        prints = [v for v in variants if standard_english(v) and v["type"] in PACK_TYPES]
        plain = [v for v in prints if not set(v.get("stamp") or []) & PROMO_COPY_STAMPS]
        prints = plain or prints
        if prints:
            fewest = min(len(v.get("stamp") or []) for v in prints)
            prints = [v for v in prints if len(v.get("stamp") or []) == fewest]
        return {version_key(v, None): version_kind(v) for v in prints}

    base_stamp = BASE_STAMPS.get(set_info["id"])
    prints = {}
    for v in variants:
        if not standard_english(v) or v["type"] not in PACK_TYPES:
            continue
        if v.get("foil") in OTHER_FOILS and not (set_info["kind"] == "energy" and v["foil"] in ENERGY_PACK_FOILS):
            continue
        if set(v.get("stamp") or []) - {base_stamp}:
            continue
        prints[version_key(v, base_stamp)] = version_kind(v)

    # Gold secret rares listed twice: once as a plain holo, once as gold. One print, the gold.
    for finish in sorted(FINISH_FOILS):
        if "holo" in prints and f"holo-{finish}" in prints:
            del prints["holo"]
            notes["listed twice: plain holo dropped beside its " + finish].append(ref)

    # A non-holo and a holo print: one is from packs, the other from a deck.
    if "normal" in prints and "holo" in prints and set_info["kind"] != "mcdonalds":
        keep = PACK_FINISH_BY_RARITY.get((set_info["era"], card["rarity"]))
        if keep is None:
            problems.add(f"normal and holo prints, no rule for rarity {card['rarity']!r}", ref)
        else:
            drop = "holo" if keep == "normal" else "normal"
            del prints[drop]
            notes[f"{drop} print beside the pack {keep} left out (deck print)"].append(ref)
    return prints


def kind_sort(kind):
    return (KIND_ORDER.index(kind) if kind in KIND_ORDER else len(KIND_ORDER), kind)


def sort_keys(set_id, local_ids, problems):
    """An integer per card for ordering: the number, then lettered cards (B, G, R, Museum) after."""
    keys = {}
    letters = sorted(i for i in local_ids if re.fullmatch(r"[A-Za-z]+", i))
    for i in local_ids:
        m = re.fullmatch(r"([A-Z]*)(\d+)", i)
        if m:
            keys[i] = int(m.group(2))
        elif i in letters:
            keys[i] = 10000 + letters.index(i)
        else:
            problems.add("card number in an unknown format", f"{set_id}-{i}")
    prefixes = {re.match(r"[A-Z]*", i).group(0) for i in local_ids if re.fullmatch(r"[A-Z]*\d+", i)}
    if len(prefixes) > 1:
        problems.add(f"mixed number prefixes {sorted(prefixes)}", set_id)
    if len(set(keys.values())) != len(keys):
        problems.add("two cards with the same sort key", set_id)
    return keys


def printed_number(set_info, local_id):
    """The number as printed (120/088, TG05/TG30, SWSH001, McDonald's 1/25), where the format is certain."""
    total = set_info["printedTotal"]
    if set_info["kind"] in ("main", "special") and local_id.isdigit() and total > 0:
        return f"{int(local_id):03d}/{total:03d}"
    m = re.fullmatch(r"(TG|GG|SV)(\d+)", local_id)
    if set_info["kind"] == "subset" and m:
        return f"{local_id}/{m.group(1)}{total:0{len(m.group(2))}d}"
    if set_info["id"] == "swshp":
        return local_id
    digits = MCDONALDS_DIGITS.get(set_info["id"])
    if digits and local_id.isdigit() and total > 0:
        return f"{int(local_id):0{digits}d}/{total:0{digits}d}"
    return None


def set_kind(set_id):
    if set_id in SUBSET_PARENTS:
        return "subset"
    if set_id in MCDONALDS:
        return "mcdonalds"
    if set_id in PROMO:
        return "promo"
    if set_id in ENERGY:
        return "energy"
    if set_id in SPECIAL:
        return "special"
    if MAIN.match(set_id):
        return "main"
    return None


def build(raw):
    problems = Problems()
    notes = collections.defaultdict(list)

    series = {s["id"]: s for s in raw["series"]}
    eras = [{"id": e, "name": series[e]["name"]["en"], "order": n + 1} for n, e in enumerate(ERAS)]

    sets = {}
    for s in raw["sets"]:
        sid = s["id"]
        if s["serie"] == "mc" and sid not in MCDONALDS:
            continue
        if sid in LEFT_OUT:
            continue
        era = MCDONALDS.get(sid, s["serie"])
        if era not in ERAS:
            continue
        kind = set_kind(sid)
        if kind is None:
            problems.add("set with no kind (main, special, promo, energy, subset, mcdonalds)", sid)
            continue
        released = s["releaseDate"]
        if isinstance(released, dict):
            released = released.get("en")
        info = {
            "id": sid, "era": era, "name": s["name"].get("en"), "code": (s.get("abbreviations") or {}).get("official"),
            "kind": kind, "parent": SUBSET_PARENTS.get(sid), "released": released,
            "printedTotal": s["cardCount"]["official"], "aliases": ALIASES.get(sid),
            "serie": s["serie"],
        }
        if not info["name"] or not re.fullmatch(r"\d{4}-\d{2}-\d{2}", released or ""):
            problems.add("set without an English name or release date", sid)
        if not info["code"]:
            notes["set without a code in TCGdex"].append(sid)
        sets[sid] = info
    for child, parent in SUBSET_PARENTS.items():
        if child not in sets or parent not in sets:
            problems.add("subset or parent missing", f"{child} -> {parent}")
    for sid, own in OWN_SUBSETS.items():
        parent = sets.get(own["parent"])
        if sid in sets or parent is None:
            problems.add("own subset already in TCGdex, or its parent missing", f"{sid} -> {own['parent']}")
            continue
        # No printed total: its cards keep their parent's numbers.
        sets[sid] = {**parent, "id": sid, "name": own["name"], "kind": "subset", "parent": own["parent"],
                     "printedTotal": 0, "aliases": None}
    own_subset_of = {card_id: sid for sid, own in OWN_SUBSETS.items() for card_id in own["cards"]}
    own_order = {card_id: n for own in OWN_SUBSETS.values() for n, card_id in enumerate(own["cards"])}
    if set(MCDONALDS_DIGITS) != set(MCDONALDS):
        problems.add("MCDONALDS_DIGITS doesn't cover exactly the McDonald's sets", sorted(set(MCDONALDS) ^ set(MCDONALDS_DIGITS)))
    for sid in set(MCDONALDS) | set(ALIASES):
        if sid not in sets:
            problems.add("listed set missing from TCGdex", sid)
    problems.exit_if_any("sets")

    # Set ID -> [(card, its versions, the set TCGdex files it under)].
    cards_by_set = collections.defaultdict(list)
    found_pack_set = set()
    found_fixes = set()
    not_english = 0
    for card in raw["cards"]:
        info = sets.get(card["setId"])
        if info is None:
            continue
        if not card["name"].get("en"):
            not_english += 1
            continue
        ref = f"{info['id']}-{card['localId']} {card['name']['en']}"
        fix = VARIANT_FIXES.get(f"{info['id']}-{card['localId']}")
        if fix:
            tcgdex_keys, variants = fix
            if [version_key(v, None) for v in variant_list(card)] != tcgdex_keys:
                problems.add("TCGdex changed a card in VARIANT_FIXES (fixed upstream?)", ref)
            card = {**card, "variants": variants}
            found_fixes.add(f"{info['id']}-{card['localId']}")
            notes["variants corrected (VARIANT_FIXES)"].append(ref)
        rarity = card["rarity"]
        if rarity not in RARITIES:
            problems.add(f"unknown rarity {rarity!r}", ref)
        if card["category"] not in CATEGORIES:
            problems.add(f"unknown category {card['category']!r}", ref)
        for t in card.get("types") or []:
            if t not in TYPES:
                problems.add(f"unknown type {t!r}", ref)
        if card.get("trainerType") and card["trainerType"] not in TRAINER_TYPES:
            problems.add(f"unknown trainer type {card['trainerType']!r}", ref)
        if card.get("energyType") and card["energyType"] not in ENERGY_TYPES:
            problems.add(f"unknown energy type {card['energyType']!r}", ref)
        if card.get("suffix") and card["suffix"] not in SUFFIXES:
            problems.add(f"unknown suffix {card['suffix']!r}", ref)

        english = [v for v in variant_list(card) if not v.get("languages") or "en" in v["languages"]]
        if english and all(v.get("size") not in (None, "standard") for v in english):
            # Oversized only, like the Jumbo cards left out with the oddities.
            notes["jumbo-only card left out"].append(ref)
            continue
        versions = pack_prints(card, info, problems, notes)
        if not versions:
            problems.add("card with no version", ref + " " + json.dumps(
                [version_key(v, None) for v in variant_list(card)]))
        bases = [k for k, kind in versions.items() if kind in ("normal", "holo")]
        if len(bases) > 1 and info["kind"] not in ("promo", "mcdonalds"):
            problems.add("more than one non-reverse print from packs", f"{ref} {sorted(bases)}")
        card_id = f"{info['id']}-{card['localId']}"
        target = PACK_SET.get(card_id) or own_subset_of.get(card_id) or info["id"]
        if target != info["id"]:
            # The image URL takes the serie from the set the card counts in.
            if target not in sets or sets[target]["serie"] != info["serie"]:
                problems.add("PACK_SET's or OWN_SUBSETS' set is missing or in another serie", f"{ref} -> {target}")
                continue
            if card_id in own_subset_of:
                notes["in a subset of our own"].append(f"{ref} -> {target}")
            else:
                notes["counted in the set whose packs it's in"].append(f"{ref} -> {target}")
        found_pack_set.add(card_id)
        cards_by_set[target].append((card, versions, info["id"]))
    for card_id in set(VARIANT_FIXES) - found_fixes:
        problems.add("card in VARIANT_FIXES not found", card_id)
    for card_id in (set(PACK_SET) | set(own_subset_of)) - found_pack_set:
        problems.add("card in PACK_SET or OWN_SUBSETS not found", card_id)
    problems.exit_if_any("cards")

    set_files = {}
    all_ids = []
    for sid, info in sets.items():
        entries = cards_by_set[sid]
        own = sort_keys(sid, [c["localId"] for c, _, src in entries if src == sid], problems)
        sort = {(sid, local_id): key for local_id, key in own.items()}
        # Cards filed under another set (PACK_SET) go after the set's own, lettered ones included. An
        # own subset's are all filed elsewhere and keep the order OWN_SUBSETS lists.
        moved = sorted(((src, c["localId"]) for c, _, src in entries if src != sid),
                       key=lambda m: (own_order.get(f"{m[0]}-{m[1]}", 0), m))
        sort.update({m: 20000 + n for n, m in enumerate(moved)})
        out_cards = []
        totals = collections.Counter()
        for card, versions, src in sorted(entries, key=lambda e: sort.get((e[2], e[0]["localId"]), 0)):
            local_id = card["localId"]
            card_id = f"{src}-{local_id}"
            subtype = (TRAINER_TYPES.get(card.get("trainerType")) if card.get("trainerType")
                       else ENERGY_TYPES.get(card.get("energyType")))
            ordered = dict(sorted(versions.items(), key=lambda kv: (kind_sort(kv[1]), kv[0])))
            entry = {
                "number": local_id,
                "from": src if src != sid else None,
                "sort": sort.get((src, local_id)),
                "printed": printed_number(sets[src], local_id),
                "name": card["name"]["en"],
                "suffix": card.get("suffix"),
                "rarity": RARITIES.get(card["rarity"]),
                "category": CATEGORIES.get(card["category"]),
                "types": [TYPES[t] for t in card.get("types") or []] or None,
                "subtype": subtype,
                "dex": card.get("dexId"),
                "illustrator": card.get("illustrator"),
                "versions": ordered,
            }
            out_cards.append({k: v for k, v in entry.items() if v is not None})
            for key, kind in ordered.items():
                totals[kind] += 1
                all_ids.append(f"{card_id}:{key}")
        info["cards"] = len(out_cards)
        info["versions"] = dict(sorted(totals.items(), key=lambda kv: kind_sort(kv[0])))
        info["master"] = sum(totals.values())
        set_files[sid] = out_cards
    problems.exit_if_any("numbers")

    if len(all_ids) != len(set(all_ids)):
        dupes = [i for i, n in collections.Counter(all_ids).items() if n > 1]
        problems.add("duplicate version IDs", dupes)
    problems.exit_if_any("version IDs")
    return eras, sets, set_files, sorted(all_ids), notes, not_english


# ---- Step 3: checks ----------------------------------------------------------------------------

def check_totals(sets, problems):
    with_subsets = collections.Counter()
    for sid, info in sets.items():
        with_subsets[info["parent"] or sid] += info["master"]
    print("\nMaster totals against published counts (the set plus its subsets):")
    for sid, published in PUBLISHED.items():
        ours = with_subsets[sid]
        count, source = published[0]
        mark = "ok  " if ours == count else "FAIL"
        print(f"  {mark} {sets[sid]['name']:<22} {ours:4}   {source} {count}")
        if ours != count:
            problems.add("master total differs from the published count", f"{sid}: ours {ours}, {source} {count}")
    for sid, published in DISPUTED.items():
        ours = with_subsets[sid]
        others = ", ".join(f"{source} {count}" for count, source in published)
        match = next((source for count, source in published if count == ours), None)
        print(f"  {'ok  ' if match else 'diff'} {sets[sid]['name']:<22} {ours:4}   (disputed: {others})")


def check_ids(ids, problems):
    removed = {}
    if REMOVED.exists():
        for line in REMOVED.read_text(encoding="utf-8").splitlines():
            if line.strip() and not line.startswith("#"):
                vid, _, reason = line.partition("\t")
                if not reason.strip():
                    problems.add("removed version ID without a reason", vid)
                removed[vid.strip()] = reason.strip()
    if not IDS.exists():
        print(f"\n{IDS.relative_to(ROOT)} doesn't exist yet: writing the first list.")
        return 0, 0
    old = {l.strip() for l in IDS.read_text(encoding="utf-8").splitlines() if l.strip() and not l.startswith("#")}
    new = set(ids)
    gone = sorted(old - new - set(removed))
    for vid in gone:
        problems.add(f"version ID would disappear (list it in {REMOVED.relative_to(ROOT)} with a reason)", vid)
    back = sorted(set(removed) & new)
    if back:
        print(f"\nBack in the catalogue after being removed: {', '.join(back)}")
    return len(new - old), len((old - new) & set(removed))


# ---- Output ------------------------------------------------------------------------------------

def line(obj):
    return json.dumps(obj, ensure_ascii=False, separators=(",", ":"))


def index_text(version, eras, sets):
    order = {e["id"]: e["order"] for e in eras}
    rows = sorted(sets.values(), key=lambda s: (order[s["era"]], s["released"], s["id"]))
    # serie: TCGdex's folder in image URLs, which isn't the era for McDonald's sets ("mc").
    fields = ["id", "era", "serie", "name", "code", "kind", "parent", "released", "printedTotal", "cards",
              "versions", "master", "aliases"]
    set_lines = [line({k: s[k] for k in fields if s.get(k) is not None}) for s in rows]
    text = (
        "{\n"
        f' "version":{line(version)},\n'
        f' "source":{line({"name": "TCGdex", "repo": "https://github.com/tcgdex/cards-database", "commit": TCGDEX_SHA, "license": "MIT"})},\n'
        ' "eras":[\n' + ",\n".join("  " + line(e) for e in eras) + "\n ],\n"
        ' "sets":[\n' + ",\n".join("  " + l for l in set_lines) + "\n ]\n}\n"
    )
    json.loads(text)
    return text


def set_text(sid, cards):
    text = "{\n" f' "set":{line(sid)},\n' ' "cards":[\n' + ",\n".join("  " + line(c) for c in cards) + "\n ]\n}\n"
    json.loads(text)
    return text


def write(files):
    OUT.mkdir(parents=True, exist_ok=True)
    stale = [p for p in OUT.glob("*.json") if p.name not in files]
    for p in stale:
        p.unlink()
    for name, text in files.items():
        (OUT / name).write_text(text, encoding="utf-8")
    return stale


def zipped_size(files):
    buf = BytesIO()
    with zipfile.ZipFile(buf, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for name, text in sorted(files.items()):
            z.writestr(name, text)
    return len(buf.getvalue())


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--reuse-dump", action="store_true", help="skip the checkout and dump if the raw file exists")
    args = parser.parse_args()

    started = time.monotonic()
    if not (args.reuse_dump and RAW.exists()):
        checkout()
        dump()
    dumped = time.monotonic()

    raw = json.loads(RAW.read_text(encoding="utf-8"))
    eras, sets, set_files, ids, notes, not_english = build(raw)

    problems = Problems()
    check_totals(sets, problems)
    added, removed = check_ids(ids, problems)
    problems.exit_if_any("checks")

    version = f"tcgdex-{TCGDEX_SHA[:7]}.{BUILD}"
    files = {"index.json": index_text(version, eras, sets)}
    files.update({f"{sid}.json": set_text(sid, cards) for sid, cards in set_files.items()})
    stale = write(files)
    IDS.parent.mkdir(parents=True, exist_ok=True)
    IDS.write_text(
        f"# Every version ID in the bundled catalogue ({version}), written by scripts/build_catalogue.py.\n"
        "# The build fails if one disappears, unless it's in removed-version-ids.txt with a reason.\n"
        + "\n".join(ids) + "\n", encoding="utf-8")
    if not REMOVED.exists():
        REMOVED.write_text(
            "# Version IDs that may disappear from the catalogue, one per line: <id><TAB><reason>.\n"
            "# Ticks on them stay in people's data, not shown or counted, and come back if the version does.\n",
            encoding="utf-8")
    finished = time.monotonic()

    if notes:
        print("\nMoved or left out by rule (check these against TCGdex when it changes):")
        for what, refs in sorted(notes.items()):
            print(f"  {what}: {len(refs)}")
            for r in refs:
                print(f"    {r}")
    if not_english:
        print(f"\nCards without an English name, left out: {not_english}")

    trackable = [s for s in sets.values() if s["kind"] != "subset"]
    kinds = collections.Counter(s["kind"] for s in sets.values())
    by_kind = collections.Counter()
    for s in sets.values():
        for k, n in s["versions"].items():
            by_kind[k] += n
    raw_bytes = sum(len(t.encode("utf-8")) for t in files.values())
    print(f"\n{version}: {len(sets)} sets ({len(trackable)} trackable, {kinds['subset']} subsets), "
          f"{sum(s['cards'] for s in sets.values())} cards, {len(ids)} versions")
    print("  sets by kind: " + ", ".join(f"{k} {n}" for k, n in sorted(kinds.items())))
    for era in eras:
        es = [s for s in sets.values() if s["era"] == era["id"]]
        print(f"  {era['name']}: {len(es)} sets, {sum(s['cards'] for s in es)} cards, {sum(s['master'] for s in es)} versions")
    print("  versions by kind: " + ", ".join(f"{k} {n}" for k, n in sorted(by_kind.items(), key=lambda kv: kind_sort(kv[0]))))
    print(f"  files: {len(files)} in {OUT.relative_to(ROOT)}, {raw_bytes / 1e6:.2f} MB raw, "
          f"{zipped_size(files) / 1e6:.2f} MB zipped")
    print(f"  version IDs: {added} new, {removed} removed with a reason; stale files deleted: {len(stale)}")
    print(f"  time: dump {dumped - started:.1f} s, build and checks {finished - dumped:.1f} s")


if __name__ == "__main__":
    main()
