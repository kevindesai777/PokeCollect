#!/bin/bash
# Captures the same 40 screens of the benchmark build, 20 in light and 20 in dark, so a UI
# refactor can be checked against a "before" set (scripts/ui_diff.swift). Dark mode is switched
# with the app's own Appearance control on the About screen; the phone's settings are left alone.
# Ends on System.
#
# Each pass starts by clearing the benchmark build's data (pm clear, that package only), so the app
# opens on the first question. It picks the Dex Challenge there and relaunches, so the Dex Challenge
# is the root and the first ten screens keep their names from before the master sets. Nothing is
# caught, so it opens the list with "Add a card by name" (sets taken before this show caught
# cards). Then it tracks Perfect Order (POR) from the Dex Challenge's "+": the set picker, the level
# step, the set at Master and at the Set level, the binder, a card page, home with both challenges,
# and the Dex Challenge opened from home (the empty collection). Nothing is ticked anywhere (catch
# effects would make shots vary), and Mark caught is never tapped. Card images are off in the
# benchmark build, so placeholders show.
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

# Waits up to 30 s for a node (as find_node), for screens that wait on data (the catalogue load).
wait_for() {
  for _ in $(seq 30); do
    find_node "$1" >/dev/null && return 0
    sleep 1
  done
  echo "never appeared: $1" >&2; exit 1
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

launch() {
  "${A[@]}" shell am force-stop "$PKG"
  "${A[@]}" shell am start -W -n "$PKG/com.pixel.pokecollect.MainActivity" >/dev/null
}

# A fresh install: the first question, then the Dex Challenge. [appearance] is set from its About.
first_question() {  # first_question <suffix> <System|Light|Dark>
  local s=$1
  "${A[@]}" shell pm clear "$PKG" >/dev/null
  launch
  wait_for "Dex Challenge"
  appearance "$2"
  shot "first-question$s"
  tap "Dex Challenge" 2
}

# Phase 4 (master sets), from the Dex Challenge as the root. Perfect Order is tracked at Master,
# then moved to the Set level.
set_screens() {  # set_screens <suffix>
  local s=$1
  tap "desc=Track something"
  wait_for "Mega Evolution"  # the eras: the catalogue has loaded
  shot "set-picker$s"
  tap "EditText" 1
  "${A[@]}" shell input text "por"; sleep 1.5
  # The keyboard's Search action clears the field's focus; Back only hid the keyboard and left
  # the cursor blinking, so the shot varied.
  "${A[@]}" shell input keyevent ENTER; sleep 1.5
  shot "set-picker-search$s"
  tap "Perfect Order"
  wait_for "Start tracking"
  shot "level$s"
  tap "Master" 1
  tap "Start tracking" 3
  shot "set-master$s"
  tap "desc=Show as a binder page"; shot "set-binder$s"
  tap "desc=Show as a list"
  tap "Spinarak" 2;     shot "card-page$s"
  "${A[@]}" shell input keyevent BACK; sleep 1.5
  tap "desc=Level and switches"
  tap "Set" 1
  tap "Save" 3;         shot "set-setlevel$s"
  tap "desc=Back" 2;    shot "home$s"
  tap "Dex Challenge" 3; shot "dex-from-home$s"
  tap "desc=Back" 2
}

screens() {  # screens <suffix>
  local s=$1
  "${A[@]}" shell am force-stop "$PKG"
  "${A[@]}" shell am start -W -n "$PKG/com.pixel.pokecollect.MainActivity" >/dev/null
  sleep 4  # dataset, counts and sprites
  # Nothing is caught after the clear: "Add a card by name" shows the list without ticking anything.
  if find_node "Add a card by name" >/dev/null; then tap "Add a card by name"; fi
  shot "collection$s"
  tap "Generation: *";  shot "menu-generation$s"; "${A[@]}" shell input keyevent BACK; sleep 1
  tap "Show: *";        shot "menu-show$s";       "${A[@]}" shell input keyevent BACK; sleep 1
  tap "Order: *";       shot "menu-order$s";      "${A[@]}" shell input keyevent BACK; sleep 1
  tap "Ask" 3;          shot "ask$s"
  # Close the keyboard first if it's up; Back on the Collection screen would leave the app.
  hide_keyboard
  tap "Back"
  tap "About";          shot "about$s"
  # Six mouse-wheel notches (64 dp each), which Compose animates to the same place every run.
  # Drags didn't: `input swipe` left a little velocity, and a held `input motionevent` drag still
  # landed up to 20 px apart on the emulator (2026-12-03).
  "${A[@]}" shell input mouse scroll 540 1500 --axis VSCROLL,-6
  sleep 1.5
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
  set_screens "$s"
}

appearance() {  # appearance System|Light|Dark
  tap "About"; tap "$1"; tap "Back"
}

"${A[@]}" shell input keyevent KEYCODE_WAKEUP
"${A[@]}" shell wm dismiss-keyguard  # no PIN on the test phones
sleep 1

echo "light → $OUT"
first_question "" Light
screens ""
echo "dark"
first_question "-dark" Dark
screens "-dark"
appearance System  # from home
