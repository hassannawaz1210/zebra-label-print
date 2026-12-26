#!/bin/sh
set -eu
cd "$(dirname "$0")/../dist"
key=${ZEBRA_SIGNING_KEY:-$HOME/.local/share/zebra-label-print/windows.pem}
openssl dgst -sha256 -sign "$key" -out signature.tmp ZebraLabelPrint.exe
cat signature.tmp ZebraLabelPrint.exe > ZebraLabelPrint.update
rm signature.tmp
