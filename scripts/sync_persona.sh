#!/usr/bin/env bash
# Regenerate chat/src/main/assets/persona/system_prompt.md from persona/persona.md.
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
src="$root/persona/persona.md"
dst="$root/chat/src/main/assets/persona/system_prompt.md"
awk '/<!-- END SYSTEM PROMPT -->/{f=0} f{print} /<!-- BEGIN SYSTEM PROMPT -->/{f=1}' "$src" > "$dst"
echo "wrote $dst ($(wc -l < "$dst") lines)"
