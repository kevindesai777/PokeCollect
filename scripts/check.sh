#!/usr/bin/env bash
# The checks before every merge into main and before every release: the release lane runs this too. There's no CI
# (Kevin, 2026-12-21): this Mac is the gate (docs/research/testing/strategy.md, L8).
#
#   scripts/check.sh                   the rules, then every test: the JVM's (the screenshots too), the Android host's
#                                      and the iOS simulator's. About 4 minutes from cold; seconds when nothing changed.
#   scripts/check.sh --fast            the rules and the JVM's tests only, while working. Not enough to merge.
#   scripts/check.sh --rules           the rules only: under a second.
#   scripts/check.sh --no-screenshots  every test, but no picture or screen reader script is compared: for a release
#                                      stopped by Skia drawing differently after a macOS update (main passed them).
#
# A picture or screen reader script that differs fails its test and leaves its diff in the module's
# build/outputs/roborazzi/. After a look change you meant, record them again and look at the diff:
#   ./gradlew :shared:jvmTest :catalog:jvmTest -Pscreenshots=record
set -uo pipefail

root="$(CDPATH='' cd "$(dirname "$0")/.." && pwd)"
cd "$root" || exit 2

fast=0
rules_only=0
screenshots=check
for arg in "$@"; do
  case "$arg" in
    --fast) fast=1 ;;
    --rules) rules_only=1 ;;
    --no-screenshots) screenshots=skip ;;
    *) echo "Unknown option: $arg (scripts/check.sh [--fast] [--rules] [--no-screenshots])" >&2; exit 2 ;;
  esac
done

failed=0
ok()   { echo "  ok    $1"; }
bad()  { echo "  FAIL  $1"; failed=1; }
note() { echo "  note  $1"; }
indent() { sed 's/^/          /'; }

echo "Rules:"

# No screen draws its own box: brutal() belongs to the design system and the catalogue's Foundations pages (CLAUDE.md,
# "The design system's rules"). Every module but those two; a line that's only a comment doesn't count.
calls="$(git grep -n -E '(^|[^A-Za-z0-9_])brutal\(' -- '*.kt' ':!designsystem/' ':!catalog/' |
  grep -v -E '^[^:]+:[0-9]+:[[:space:]]*(//|/?\*)')"
if [[ -z "$calls" ]]; then ok "no screen calls brutal()"; else bad "screens call brutal(): use a design system component"; indent <<<"$calls"; fi

# Nothing private is tracked in the public repo (quotePath off: names as they are, accents included).
tracked="$(git -c core.quotePath=false ls-files)"
# 1. Nothing .gitignore or .git/info/exclude leaves out: the catalogue, docs/, keys, sprites, the model, store notes.
ignored="$(git -c core.quotePath=false ls-files -ci --exclude-standard)"
if [[ -z "$ignored" ]]; then ok "nothing ignored is tracked"; else bad "ignored files are tracked (git add -f?)"; indent <<<"$ignored"; fi
# 2. Nothing the private repository holds (git private: the catalogue and its scripts, docs/, CLAUDE.md, the store
#    notes), even were its line dropped from .gitignore.
if git config alias.private >/dev/null 2>&1; then
  private_files="$(git private -c core.quotePath=false ls-files --full-name -- ':/' 2>/dev/null)"
  if [[ -z "$private_files" ]]; then
    bad "git private lists no files: is ../PokeCollect-private.git there?"
  else
    both="$(comm -12 <(sort <<<"$tracked") <(sort <<<"$private_files"))"
    if [[ -z "$both" ]]; then ok "nothing the private repository holds is tracked ($(wc -l <<<"$private_files" | tr -d ' ') files)"
    else bad "private files are tracked"; head -20 <<<"$both" | indent; fi
  fi
else
  note "no private repository here (a public clone): its files not compared"
fi
# 3. Keys and sprites by name, as .gitignore names them, and keys by what's in them.
secret_names="$(grep -E '(^|/)(keystore\.properties|analytics\.properties|local\.properties|\.env(\..*)?|Analytics\.xcconfig|AuthKey_[^/]*)$|service-account[^/]*\.json$|\.(jks|keystore|p8|p12|mobileprovision|litertlm)$|^shared/src/commonMain/composeResources/files/sprites/' <<<"$tracked" |
  grep -v -E '(^|/)\.env\.example$')"
if [[ -z "$secret_names" ]]; then ok "no keys, sprites or model tracked"; else bad "keys, sprites or the model are tracked"; indent <<<"$secret_names"; fi
secret_text="$(git grep -n -I -E 'phc_[A-Za-z0-9]{20,}|BEGIN [A-Z ]*PRIVATE KEY|"type": *"service_account"' -- . ':!scripts/check.sh')"
if [[ -z "$secret_text" ]]; then ok "no key in a tracked file's text"; else bad "a key in a tracked file's text"; cut -c1-120 <<<"$secret_text" | indent; fi

# No AI attribution (CLAUDE.md, "Constraints"): not in the commits that aren't on GitHub yet, nor in a tracked file.
# A merge commit is written after this runs: .git/hooks/pre-push checks what's pushed.
signature='co-authored-by:.*(claude|anthropic)|noreply@anthropic\.com|generated (with|by)[^a-z]*(\[)?claude|assisted-by:.*claude'
if git rev-parse --verify -q origin/main >/dev/null; then
  attributed="$(git log --format='%h %s%n%b' origin/main..HEAD | grep -i -E "$signature")"
  if [[ -z "$attributed" ]]; then ok "no AI attribution in commits not on origin/main"
  else bad "AI attribution in commits not on origin/main"; indent <<<"$attributed"; fi
else
  note "no origin/main: commit messages not checked"
fi
in_files="$(git grep -n -i -E "$signature" -- . ':!scripts/check.sh')"
if [[ -z "$in_files" ]]; then ok "no AI attribution in tracked files"; else bad "AI attribution in tracked files"; indent <<<"$in_files"; fi

if (( rules_only )); then
  echo
  if (( failed )); then echo "Rules FAILED."; exit 1; fi
  echo "Rules passed. No tests run."
  exit 0
fi

tasks=(:shared:jvmTest :designsystem:jvmTest :catalog:jvmTest)
if (( ! fast )); then
  tasks+=(:shared:testAndroidHostTest :designsystem:testAndroidHostTest :shared:iosSimulatorArm64Test :designsystem:iosSimulatorArm64Test)
fi
echo
echo "Tests: ${tasks[*]}"
if [[ "$screenshots" == skip ]]; then note "pictures and screen reader scripts NOT compared (--no-screenshots)"; fi
if (( fast )); then echo "  (quiet until the end: about half a minute)"; else echo "  (quiet until the end: about 2–4 minutes from cold)"; fi
# --continue: every task runs, so one failure doesn't hide another. -Pscreenshots pins the mode: a screenshots=record
# left in ~/.gradle/gradle.properties would otherwise record instead of check, and always pass. Kotlin/Native's linker
# warns about its own cache ("could not open '…/.konan/…per-file-cache…'") on every iOS test link: noise, not about
# this code, so only counted.
log="$(mktemp -t pokecollect-check)"
trap 'rm -f "$log"' EXIT
./gradlew --continue --quiet --console=plain -Pscreenshots="$screenshots" "${tasks[@]}" >"$log" 2>&1
gradle=$?
cache_noise="^warning: could not open '.*/\\.konan/"
grep -v -E "$cache_noise" "$log"
hidden="$(grep -c -E "$cache_noise" "$log")"
if (( hidden > 0 )); then echo "  ($hidden warnings from Kotlin/Native's own cache hidden)"; fi

# One line a test task, from its JUnit results (a task that was up to date keeps its last run's, which still hold), then
# every failed test and the diffs its screenshot checks left. A task with no results fails: it ran nothing, or its
# results moved, and either way it checked nothing.
python3 -I - "$root" "$gradle" "${tasks[@]}" <<'PY'
import glob, os, sys, xml.etree.ElementTree as ET
root, gradle, tasks = sys.argv[1], int(sys.argv[2]), sys.argv[3:]
if gradle != 0:
    print("  Gradle failed, so a task may not have run: an ok below can be an earlier run's.")
failures = []
failing_modules = set()
bad = False
for task in tasks:
    module, name = task.strip(":").split(":")
    total = failed = skipped = 0
    for path in glob.glob(os.path.join(root, module, "build/test-results", name, "*.xml")):
        suite = ET.parse(path).getroot()
        total += int(suite.get("tests", 0)); skipped += int(suite.get("skipped", 0))
        for case in suite.iter("testcase"):
            problem = case.find("failure")
            if problem is None:
                problem = case.find("error")
            if problem is not None:
                failed += 1
                message = (problem.get("message") or "").replace(root + "/", "").strip().splitlines()
                failures.append(f"{case.get('classname')}.{case.get('name')}: {message[0] if message else ''}"[:220])
    if failed and name == "jvmTest":
        failing_modules.add(module)
    if failed or not total:
        bad = True
    state = "FAIL" if failed or not total else "ok  "
    print(f"  {state}  {task}: {total} tests" + (f", {failed} failed" if failed else "") + (f", {skipped} skipped" if skipped else "")
          + ("" if total else " (no results: it checked nothing)"))
for line in failures:
    print(f"          {line}")
# Only a failing module's: a passing task may have come from the cache, leaving an earlier run's diffs in place.
diffs = sorted(path for module in failing_modules for pattern in ("*_compare.png", "*.reader_actual.txt")
               for path in glob.glob(os.path.join(root, module, "build/outputs/roborazzi", pattern)))
if diffs:
    print("  Diffs (saved | diff | new, or the new screen reader script):")
    for path in diffs:
        print(f"          {os.path.relpath(path, root)}")
sys.exit(1 if bad else 0)
PY
summary=$?

echo
if (( gradle != 0 )); then failed=1; echo "Gradle failed (exit $gradle): see its output above."; fi
if (( summary != 0 )); then failed=1; fi
if (( failed )); then echo "Checks FAILED."; exit 1; fi
if [[ "$screenshots" == skip ]]; then echo "Checks passed, WITHOUT the screenshots."
elif (( fast )); then echo "Fast checks passed. Run scripts/check.sh without --fast before merging."
else echo "All checks passed."; fi
