#!/bin/bash
# Složí samostatný plugin SquareStar-Cekarna.jar z přeložených tříd (po mvn package)
set -e; cd "$(dirname "$0")/.."; T=$(mktemp -d); mkdir -p "$T/cz/adrrex/squarestar"
cp -r target/classes/cz/adrrex/squarestar/cekarna "$T/cz/adrrex/squarestar/"
V=$(grep '^version:' src/main/resources/plugin.yml | cut -d' ' -f2)
printf 'name: SquareStarCekarna\nversion: %s\nmain: cz.adrrex.squarestar.cekarna.Cekarna\napi-version: "1.21"\nauthor: AdrrexStudio\ndescription: Cekarna s hrami, nez se SquareStar aktualizuje\n' "$V" > "$T/plugin.yml"
rm -f target/SquareStar-Cekarna.jar; (cd "$T" && zip -qr - .) > target/SquareStar-Cekarna.jar; rm -r "${T:?}"
