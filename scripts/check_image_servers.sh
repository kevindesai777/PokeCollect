#!/usr/bin/env bash
# Checks the backup image servers the app falls back on when TCGdex's main one fails (ImageServers.kt): each must serve
# a card picture and give a 404 for one that doesn't exist, as the main server does. TCGdex doesn't document these names
# (they're in its servers' certificates), so a rename would otherwise only show in the next outage. The release lane
# runs this first; it reads the names from the Kotlin source, so the two can't drift apart.
#
#   scripts/check_image_servers.sh
set -uo pipefail

source_file="$(cd "$(dirname "$0")/.." && pwd)/shared/src/commonMain/kotlin/com/pixel/pokecollect/images/ImageServers.kt"
main="$(grep -oE 'MAIN = "https://[^"]+"' "$source_file" | grep -oE 'https://[^"]+')"
backups="$(sed -n '/val backups = listOf(/,/)/p' "$source_file" | grep -oE 'https://[a-z0-9.-]+')"
[[ -n "$main" && -n "$backups" ]] || { echo "No image servers found in $source_file" >&2; exit 1; }

# Base Set Charizard is on every server; Base Set has no card 999.
present=/en/base/base1/4/low.webp
absent=/en/base/base1/999/low.webp

failed=0
ok()  { echo "  ok    $1"; }
bad() { echo "  FAIL  $1"; failed=1; }
fetch() {
  local out
  out="$(curl -sS -o /dev/null -w '%{http_code} %{content_type}' --max-time 20 "$1" 2>/dev/null)" && echo "$out" || echo "no answer"
}

echo "Backup image servers:"
for server in $backups; do
  got="$(fetch "$server$present")"
  if [[ "$got" != "200 image/"* ]]; then bad "$server$present: $got"; continue; fi
  got="$(fetch "$server$absent")"
  if [[ "$got" != "404 "* ]]; then bad "$server$absent: $got (should be a 404)"; continue; fi
  ok "$server"
done

# The main server being down doesn't stop a release: that's what the backups are for.
got="$(fetch "$main$present")"
if [[ "$got" == "200 image/"* ]]; then ok "$main (main)"; else echo "  note  $main is failing right now ($got)"; fi

if (( failed )); then
  echo
  echo "A backup server isn't working. If TCGdex renamed it, its certificate lists the new name:"
  for server in $backups; do
    host="${server#https://}"
    names="$(echo | openssl s_client -connect "$host:443" -servername "${main#https://}" 2>/dev/null |
      openssl x509 -noout -ext subjectAltName 2>/dev/null | grep -oE 'DNS:[^,]+' | tr '\n' ' ')"
    echo "  $host → ${names:-no certificate}"
  done
  echo "Fix ImageHosts in $source_file (or drop the server), then release again."
  exit 1
fi
