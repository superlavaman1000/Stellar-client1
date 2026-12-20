#!/usr/bin/env bash
# Copies the files that must stay public from the private source repo into a
# checkout of the public repo (superlavaman1000/Stellar-client1), which hosts
# the website, the releases and the data files launchers read.
# Usage: tools/sync-public.sh <source checkout> <public checkout>
set -euo pipefail
src=$1
pub=$2

# Only these paths are published. Launchers and the mod read data/, styles.json,
# public.json and icon.png from raw.githubusercontent.com, so keep their paths.
PUBLIC_PATHS=(
  site
  data
  src/main/resources/assets/stellar/pvp/styles.json
  src/main/resources/assets/stellar/configs/public.json
  launcher/src/main/stellar-modules.json
  launcher/assets/icon.png
  LICENSE
  PRIVACY.md
  THIRD_PARTY_NOTICES.md
  # Licence texts THIRD_PARTY_NOTICES.md links to.
  launcher/src/renderer/fonts/OFL-NunitoSans.txt
  launcher/src/renderer/icons/phosphor/LICENSE.txt
  launcher/src/renderer/sounds/LICENSES.md
  src/main/resources/assets/stellar/font/ofl_nunito_sans.txt
  src/main/resources/assets/stellar/sounds/ui/licenses.md
)

find "$pub" -mindepth 1 -maxdepth 1 ! -name .git -exec rm -rf {} +
for p in "${PUBLIC_PATHS[@]}"; do
  mkdir -p "$pub/$(dirname "$p")"
  cp -R "$src/$p" "$pub/$p"
done
rm -rf "$pub/site/dist"
find "$pub/site" -name __pycache__ -type d -prune -exec rm -rf {} +
cp "$src/.github/public/README.md" "$pub/README.md"
mkdir -p "$pub/.github/workflows"
cp "$src/.github/public/pages.yml" "$pub/.github/workflows/pages.yml"
printf 'site/dist/\n__pycache__/\n' > "$pub/.gitignore"
