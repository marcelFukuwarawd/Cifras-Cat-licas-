#!/bin/sh
# Baixa o modelo de voz em português (Vosk, licença Apache 2.0, ~31 MB) para dentro do app.
set -e
cd "$(dirname "$0")"
DESTINO=app/src/main/assets/modelo-pt
[ -f "$DESTINO/uuid" ] && { echo "Modelo já presente."; exit 0; }
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
curl -fL -o "$TMP/m.zip" https://alphacephei.com/vosk/models/vosk-model-small-pt-0.3.zip
unzip -q "$TMP/m.zip" -d "$TMP"
rm -rf "$DESTINO"
mv "$TMP/vosk-model-small-pt-0.3" "$DESTINO"
echo "vosk-model-small-pt-0.3" > "$DESTINO/uuid" # o Vosk usa este arquivo para saber se já descompactou
