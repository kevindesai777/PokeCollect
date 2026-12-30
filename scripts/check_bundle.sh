#!/usr/bin/env bash
# Checks a release bundle before it goes to Play: signed, the model in the on-demand AI pack, the card
# catalogue, sprites and licence texts in the base, the Baseline Profile, INTERNET (card images) but no AD_ID, no
# 32-bit libraries.
#
#   scripts/check_bundle.sh [path/to/app.aab]   (default: the bundleRelease output)
set -uo pipefail

aab="${1:-$(cd "$(dirname "$0")/.." && pwd)/androidApp/build/outputs/bundle/release/androidApp-release.aab}"
[[ -f "$aab" ]] || { echo "No bundle at $aab" >&2; exit 1; }

failed=0
ok()  { echo "  ok    $1"; }
bad() { echo "  FAIL  $1"; failed=1; }

listing="$(unzip -l "$aab")"
manifest="$(bundletool dump manifest --bundle="$aab")"

# File size, not du: du counts disk blocks, which differ between identical builds.
echo "$(basename "$aab"): $(awk -v b="$(stat -f %z "$aab")" 'BEGIN { printf "%.1f MB", b / 1e6 }')"
echo "$manifest" | grep -oE '(package|versionCode|versionName|minSdkVersion|targetSdkVersion)="[^"]+"' | sed 's/^/        /'

if jarsigner -verify "$aab" 2>&1 | grep -q "jar verified"; then
  ok "signed ($(keytool -printcert -jarfile "$aab" 2>/dev/null | grep -m1 'Owner:' | sed 's/^ *Owner: //'))"
else
  bad "not signed: create keystore.properties (see androidApp/build.gradle.kts) and rebuild"
fi

grep -q "gemma_pack/assets/gemma3-1b-it-int4.litertlm" <<<"$listing" && ok "model in gemma_pack" || bad "model missing from gemma_pack (scripts/stage_model.sh)"
bundletool dump manifest --bundle="$aab" --module=gemma_pack 2>/dev/null | grep -q "dist:on-demand" \
  && ok "gemma_pack is on-demand" || bad "gemma_pack is not on-demand"

# The catalogue: the index, and a file for every set and every other language it lists.
catalogue='base/assets/composeResources/pokecollect.shared.generated.resources/files/catalogue'
if index="$(unzip -p "$aab" "$catalogue/index.json" 2>/dev/null)" && [[ -n "$index" ]]; then
  absent=0
  for id in $(jq -r '.sets[].id' <<<"$index"); do
    grep -qF "$catalogue/$id.json" <<<"$listing" || { bad "catalogue file missing: $id.json"; absent=1; }
  done
  # Another language's names: without its file, the app loads the catalogue in English only.
  for code in $(jq -r '.languages[]?' <<<"$index"); do
    grep -qF "$catalogue/names-$code.json" <<<"$listing" || { bad "catalogue names missing: names-$code.json"; absent=1; }
  done
  (( absent == 0 )) && ok "catalogue $(jq -r .version <<<"$index"): $(jq '.sets | length' <<<"$index") sets"
else
  bad "no catalogue (files/catalogue/index.json)"
fi

sprites=$(grep -c 'files/sprites/.*\.png' <<<"$listing")
(( sprites > 0 )) && ok "$sprites sprites" || bad "no sprites (scripts/fetch_sprites.py, then ./gradlew :shared:clean)"

missing=0
for f in Gemma-Terms-of-Use NOTICE Apache-2.0 TCGdex-MIT SpaceGrotesk-OFL JetBrainsMono-OFL; do
  grep -q "files/licenses/$f.txt" <<<"$listing" || { bad "licence text missing: $f.txt"; missing=1; }
done
(( missing == 0 )) && ok "licence texts"

# INTERNET is for card images only (TCGdex's image server); AD_ID would mean an ads or analytics SDK slipped in.
grep -q '"android.permission.INTERNET"' <<<"$manifest" && ok "INTERNET (card images)" || bad "no INTERNET permission: card images can't load"
grep -qE '"[^"]*permission.AD_ID"' <<<"$manifest" && bad "unexpected AD_ID permission" || ok "no AD_ID permission"

# The Baseline Profile (:baselineprofile generates it), for Play to install with the app: without the app's rules a fresh
# install runs our code interpreted until the JIT catches up. The libraries' profiles alone also compile to a
# baseline.prof of about the same size (11.6 KB against 14.3 KB, R8 having renamed our classes), so the bundle can't
# show whether ours went in. The release build's merged profile, from before R8, can: it's read when this checks the
# bundleRelease output, which the release lane always does.
root="$(cd "$(dirname "$0")/.." && pwd)"
app_rules() { grep -c '^[HSP]*Lcom/pixel/pokecollect/' "$1" 2>/dev/null || true; }
committed=$(app_rules "$root/androidApp/src/main/generated/baselineProfiles/baseline-prof.txt")
merged_file="$root/androidApp/build/intermediates/merged_art_profile/release/mergeReleaseArtProfile/baseline-prof.txt"
if (( ${committed:-0} == 0 )); then
  bad "no Baseline Profile for the app's code (./gradlew :androidApp:generateBaselineProfile on a phone)"
elif ! grep -q "BUNDLE-METADATA/com.android.tools.build.profiles/baseline.prof" <<<"$listing"; then
  bad "no compiled Baseline Profile in the bundle"
elif ! [[ "$aab" -ef "$root/androidApp/build/outputs/bundle/release/androidApp-release.aab" ]]; then
  ok "Baseline Profile in the bundle ($committed app rules committed; not checked that this bundle has them)"
elif merged=$(app_rules "$merged_file") && (( ${merged:-0} == committed )); then
  ok "Baseline Profile ($merged rules for the app's own code went into this build)"
else
  bad "the release build's merged profile has ${merged:-no} of the $committed app rules ($merged_file; check the baselineProfile setup)"
fi

grep -qE "lib/(armeabi-v7a|x86)/" <<<"$listing" && bad "32-bit libraries in the bundle" || ok "64-bit libraries only"
grep -q 'android:debuggable="true"' <<<"$manifest" && bad "debuggable" || ok "not debuggable"

exit $failed
