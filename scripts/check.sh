#!/usr/bin/env bash
# The checks before every merge into main and before every release: the release lane runs this too. There's no CI
# (Kevin, 2026-12-21): this Mac is the gate (docs/research/testing/strategy.md, L8).
#
#   scripts/check.sh           the rules, then every test: the JVM's (the screenshots too), the Android host's and the
#                              iOS simulator's. About 4 minutes from cold; seconds when nothing changed.
#   scripts/check.sh --fast    the rules and the JVM's tests only, while working. Not enough to merge.
#   scripts/check.sh --rules   the rules only: seconds.
#
# A picture or screen reader script that differs fails its test and leaves its diff in the module's
# build/outputs/roborazzi/. After a look change you meant, record them again and look at the diff:
#   ./gradlew :shared:jvmTest :catalog:jvmTest -Pscreenshots=record
set -uo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$root" || exit 2

fast=0
rules_only=0
for arg in "$@"; do
  case "$arg" in
    --fast) fast=1 ;;
    --rules) rules_only=1 ;;
    *) echo "Unknown option: $arg (scripts/check.sh [--fast | --rules])" >&2; exit 2 ;;
  esac
done

failed=0
ok()   { echo "  ok    $1"; }
bad()  { echo "  FAIL  $1"; failed=1; }
note() { echo "  note  $1"; }

echo "Rules:"

# No screen draws its own box: brutal() belongs to the design system and the catalogue's Foundations pages (CLAUDE.md,
# "The design system's rules"). A call in a comment doesn't count.
calls="$(git grep -n -E '(^|[^A-Za-z0-9_])brutal\(' -- 'shared/src' 'androidApp/src' | grep -v -E '^[^:]+:[0-9]+:[[:space:]]*(//|\*)')"
if [[ -z "$calls" ]]; then ok "no screen calls brutal()"; else bad "screens call brutal(): use a design system component"; echo "$calls" | sed 's/^/          /'; fi

# Nothing private is tracked in the public repo. Private means what the private repository tracks (git private: the
# catalogue and its scripts, docs/, CLAUDE.md, the store notes), plus the sprites and the keys, which no repository holds.
tracked="$(git ls-files)"
if git config alias.private >/dev/null 2>&1; then
  private_files="$(git private ls-files --full-name -- ':/' 2>/dev/null)"
  if [[ -z "$private_files" ]]; then
    bad "git private lists no files: is ../PokeCollect-private.git there?"
  else
    both="$(comm -12 <(sort <<<"$tracked") <(sort <<<"$private_files"))"
    if [[ -z "$both" ]]; then ok "nothing the private repository holds is tracked here ($(wc -l <<<"$private_files" | tr -d ' ') files)"
    else bad "private files are tracked in the public repo"; echo "$both" | head -20 | sed 's/^/          /'; fi
  fi
else
  note "no private repository here (a public clone): only the sprites and keys checked"
fi
secrets="$(grep -E '(^|/)(keystore\.properties|analytics\.properties|local\.properties|\.env|Analytics\.xcconfig)$|\.(jks|keystore|p8|p12|mobileprovision)$|^shared/src/commonMain/composeResources/files/sprites/' <<<"$tracked")"
if [[ -z "$secrets" ]]; then ok "no sprites or keys tracked"; else bad "sprites or keys are tracked"; echo "$secrets" | sed 's/^/          /'; fi

# No AI attribution (CLAUDE.md, "Constraints"): not in the commits that aren't on GitHub yet, nor in a tracked file.
signature='co-authored-by:.*(claude|anthropic)|generated with[^a-z]*(\[)?claude'
if git rev-parse --verify -q origin/main >/dev/null; then
  attributed="$(git log --format='%h %s%n%b' origin/main..HEAD | grep -i -E "$signature")"
  if [[ -z "$attributed" ]]; then ok "no AI attribution in commits not on origin/main"
  else bad "AI attribution in commits not on origin/main"; echo "$attributed" | sed 's/^/          /'; fi
else
  note "no origin/main: commit messages not checked"
fi
in_files="$(git grep -n -i -E "$signature" -- . ':!scripts/check.sh')"
if [[ -z "$in_files" ]]; then ok "no AI attribution in tracked files"; else bad "AI attribution in tracked files"; echo "$in_files" | sed 's/^/          /'; fi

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
if (( fast )); then echo "  (quiet until the end: about half a minute)"; else echo "  (quiet until the end: about 2–4 minutes from cold)"; fi
# --continue: every task runs, so one failure doesn't hide another. Kotlin/Native's linker warns about its own cache
# ("could not open '…/.konan/…per-file-cache…'") on every iOS test link: noise, not about this code, so only counted.
log="$(mktemp -t pokecollect-check)"
./gradlew --continue --quiet --console=plain "${tasks[@]}" >"$log" 2>&1
gradle=$?
cache_noise="^warning: could not open '.*/\\.konan/"
grep -v -E "$cache_noise" "$log"
hidden="$(grep -c -E "$cache_noise" "$log")"
rm -f "$log"
if (( hidden > 0 )); then echo "  ($hidden warnings from Kotlin/Native's own cache hidden)"; fi

# One line a test task, from its JUnit results (a task that was up to date keeps its last run's, which still hold), then
# every failed test and the diffs its screenshot checks left.
python3 -I - "$root" "$gradle" "${tasks[@]}" <<'PY'
import glob, os, sys, xml.etree.ElementTree as ET
root, gradle, tasks = sys.argv[1], int(sys.argv[2]), sys.argv[3:]
if gradle != 0:
    print("  Gradle failed, so a task may not have run: an ok below can be an earlier run's.")
failures = []
failing_modules = set()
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
    state = "FAIL" if failed else ("ok  " if total else "none")
    print(f"  {state}  {task}: {total} tests" + (f", {failed} failed" if failed else "") + (f", {skipped} skipped" if skipped else ""))
for line in failures:
    print(f"          {line}")
# Only a failing module's: a passing task may have come from the cache, leaving an earlier run's diffs in place.
diffs = sorted(path for module in failing_modules for pattern in ("*_compare.png", "*.reader_actual.txt")
               for path in glob.glob(os.path.join(root, module, "build/outputs/roborazzi", pattern)))
if diffs:
    print("  Diffs (saved | diff | new, or the new screen reader script):")
    for path in diffs:
        print(f"          {os.path.relpath(path, root)}")
PY

echo
if (( gradle != 0 )); then failed=1; echo "Gradle failed (exit $gradle): see its output above."; fi
if (( failed )); then echo "Checks FAILED."; exit 1; fi
if (( fast )); then echo "Fast checks passed. Run scripts/check.sh without --fast before merging."; else echo "All checks passed."; fi
