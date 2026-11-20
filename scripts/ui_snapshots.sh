#!/bin/bash
# Captures the same screens of the benchmark build in light and dark, so a UI refactor can be
# checked against a "before" set (scripts/ui_diff.swift). Dark mode is switched with the app's own
# Appearance control on the About screen; the phone's settings are left alone. Ends on System.
#
# Install the build first: ./gradlew :androidApp:installBenchmark
#
#   scripts/ui_snapshots.sh <serial> <outdir>
set -euo pipefail

SERIAL=${1:?serial}
OUT=${2:?output directory}
PKG=com.pixel.pokecollect.benchmark
A=(adb -s "$SERIAL")
mkdir -p "$OUT"

# The centre of the first node whose text or content-desc is exactly (or, with a trailing *,
# starts with) the given value. "desc=…" looks at content-desc only; "EditText" finds the first
# text field (its placeholder isn't exposed). Compose exposes semantics to uiautomator.
find_node() {
  "${A[@]}" shell uiautomator dump /sdcard/ui.xml >/dev/null
  "${A[@]}" shell cat /sdcard/ui.xml | python3 -I -c '
import re, sys, xml.etree.ElementTree as ET
want = sys.argv[1]
prefix = want.endswith("*")
want = want.rstrip("*")
desc_only = want.startswith("desc=")
want = want.removeprefix("desc=")
for n in ET.fromstring(sys.stdin.read()).iter("node"):
    if want == "EditText" and n.get("class", "").endswith("EditText"):
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
        print((x1 + x2) // 2, (y1 + y2) // 2)
        sys.exit(0)
    for v in ((n.get("content-desc", ""),) if desc_only else (n.get("text", ""), n.get("content-desc", ""))):
        if (v.startswith(want) if prefix else v == want):
            x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
            print((x1 + x2) // 2, (y1 + y2) // 2)
            sys.exit(0)
sys.exit(1)
' "$1"
}

tap() {
  local xy
  xy=$(find_node "$1") || { echo "not on screen: $1" >&2; exit 1; }
  # shellcheck disable=SC2086
  "${A[@]}" shell input tap $xy
  sleep "${2:-1.5}"
}

hide_keyboard() {
  if "${A[@]}" shell dumpsys input_method | grep -q 'mInputShown=true'; then
    "${A[@]}" shell input keyevent BACK; sleep 1
  fi
}

shot() {
  "${A[@]}" exec-out screencap -p > "$OUT/$1.png"
  echo "  $1"
}

screens() {  # screens <suffix>
  local s=$1
  "${A[@]}" shell am force-stop "$PKG"
  "${A[@]}" shell am start -W -n "$PKG/com.pixel.pokecollect.MainActivity" >/dev/null
  sleep 4  # dataset, counts and sprites
  shot "collection$s"
  tap "Generation: *";  shot "menu-generation$s"; "${A[@]}" shell input keyevent BACK; sleep 1
  tap "Show: *";        shot "menu-show$s";       "${A[@]}" shell input keyevent BACK; sleep 1
  tap "Order: *";       shot "menu-order$s";      "${A[@]}" shell input keyevent BACK; sleep 1
  tap "Ask" 3;          shot "ask$s"
  # Close the keyboard first if it's up; Back on the Collection screen would leave the app.
  hide_keyboard
  tap "Back"
  tap "About";          shot "about$s"
  # A drag that holds still before lifting, so nothing flings: the list moves by the same
  # distance every run (`input swipe` leaves a little velocity, which varied by a few pixels).
  "${A[@]}" shell 'input motionevent DOWN 540 1800
    for y in 1700 1600 1500 1400 1300 1200 1100 1000 900 800 700 600; do input motionevent MOVE 540 $y; done
    sleep 0.5; input motionevent UP 540 600'
  sleep 1
  shot "about-scrolled$s"
  "${A[@]}" shell input keyevent BACK; sleep 1.5  # the top bar has scrolled away
  # A search with no match ("Ask about it"), then the same words sent from Ask: cards heard,
  # "Mark 2 caught", and with both unticked "Nothing to add". Mark caught is never tapped.
  tap "EditText" 1
  "${A[@]}" shell input text "pikachu%seevee"; sleep 1.5
  hide_keyboard
  shot "search-nomatch$s"
  tap "Ask about it" 3
  tap "desc=Ask" 10  # send; the cards are matched without the model
  hide_keyboard
  shot "heard$s"
  tap "Pikachu" 1; tap "Eevee" 1
  shot "heard-none$s"
  "${A[@]}" shell input keyevent BACK; sleep 1
}

appearance() {  # appearance System|Light|Dark
  tap "About"; tap "$1"; tap "Back"
}

"${A[@]}" shell input keyevent KEYCODE_WAKEUP
"${A[@]}" shell wm dismiss-keyguard  # no PIN on the test phones
sleep 1

echo "light → $OUT"
"${A[@]}" shell am force-stop "$PKG"
"${A[@]}" shell am start -W -n "$PKG/com.pixel.pokecollect.MainActivity" >/dev/null; sleep 3
appearance Light
screens ""
echo "dark"
appearance Dark
screens "-dark"
appearance System
