#!/usr/bin/env bash
# Regenerate the bundled persona prompts:
#   persona/persona.md                         -> chat/src/main/assets/persona/system_prompt.md (Maya)
#   docs/PERSONAS.md (BEGIN/END SYSTEM PROMPT <id>) -> chat/src/main/assets/persona/<id>.md
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
assets="$root/chat/src/main/assets/persona"
src="$root/persona/persona.md"
dst="$assets/system_prompt.md"
awk '/<!-- END SYSTEM PROMPT -->/{f=0} f{print} /<!-- BEGIN SYSTEM PROMPT -->/{f=1}' "$src" > "$dst"
echo "wrote $dst ($(wc -l < "$dst") lines)"
for id in adult_woman young_man adult_man; do
  out="$assets/$id.md"
  awk -v b="<!-- BEGIN SYSTEM PROMPT $id -->" -v e="<!-- END SYSTEM PROMPT $id -->" '$0==e{f=0} f{print} $0==b{f=1}' "$root/docs/PERSONAS.md" > "$out"
  [[ -s "$out" ]] || { echo "no prompt block for $id in docs/PERSONAS.md" >&2; exit 1; }
  echo "wrote $out ($(wc -l < "$out") lines)"
done
