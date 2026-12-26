#!/usr/bin/env bash
# Starts a Forge server, exercises Aetherfall content and fails on load errors.
set -u
cd "$1"
LOG=console.log
: > "$LOG"
rm -f in; mkfifo in
bash run.sh nogui < in > "$LOG" 2>&1 &
PID=$!
exec 3> in
for _ in $(seq 1 600); do
  grep -q 'Done (' "$LOG" && break
  kill -0 "$PID" 2>/dev/null || break
  sleep 1
done
if ! grep -q 'Done (' "$LOG"; then
  echo "::error::Server did not finish starting"; tail -80 "$LOG"; kill "$PID" 2>/dev/null; exit 1
fi
say() { echo "$1" >&3; sleep "${2:-1}"; }
say 'forceload add 0 0 80 80' 5
say 'place structure aetherfall:keep 8 100 8' 5
say 'place structure aetherfall:spire 60 100 60' 5
say 'locate structure aetherfall:keep' 10
say 'execute in minecraft:the_nether run locate structure aetherfall:ossuary' 10
say 'execute in minecraft:the_nether run locate structure aetherfall:citadel' 10
for i in 1 2 3 4; do say "execute positioned 8 200 8 run function aetherfall:boss/spawn$i"; done
say 'execute if entity @e[tag=afB1] if entity @e[tag=afB2] if entity @e[tag=afB3] if entity @e[tag=afB4] run say AF_BOSSES_OK' 10
say 'stop'
exec 3>&-
for _ in $(seq 1 90); do kill -0 "$PID" 2>/dev/null || break; sleep 1; done
kill "$PID" 2>/dev/null
echo "----- command results"; grep -E 'nearest|Generated structure|Could not find|Failed to place|AF_BOSSES_OK' "$LOG"
FAIL=0
BAD=$(grep -iE "Failed to load function|Couldn't (parse|load|read)|Parsing error loading|Unbound values|Registry loading errors|Failed to parse|Exception ticking" "$LOG" | head -40)
[ -n "$BAD" ] && { echo "::error::Load errors found"; echo "$BAD"; FAIL=1; }
grep -q 'AF_BOSSES_OK' "$LOG" || { echo "::error::Not all bosses could be summoned"; FAIL=1; }
[ "$(grep -c 'Generated structure' "$LOG")" -ge 2 ] || { echo "::error::A dungeon could not be placed"; FAIL=1; }
[ "$(grep -c 'The nearest aetherfall' "$LOG")" -ge 3 ] || { echo "::error::A dungeon could not be located"; FAIL=1; }
[ "$FAIL" = 0 ] && echo "All checks passed"
exit "$FAIL"
