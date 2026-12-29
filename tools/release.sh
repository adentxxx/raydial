#!/bin/bash
# Makes the files for a GitHub release. For the owner of the release key:
#   KEYSTORE=/path/to/raydial-release.jks KEYSTORE_PASS=... bash tools/release.sh
# Result: out/release/raydial-VERSION.zip, .apk and checksums. Upload them to Releases, never to the code.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${KEYSTORE:?Set KEYSTORE to the release key}" "${KEYSTORE_PASS:?Set KEYSTORE_PASS}"
VERSION=$(sed -n 's/.*versionName="\([^"]*\)".*/\1/p' app/AndroidManifest.xml)
grep -qF "## [$VERSION]" CHANGELOG.md || { echo "CHANGELOG.md has no section for $VERSION"; exit 1; }
bash build.sh
NAME=raydial-$VERSION; DIR=out/release; mkdir -p "$DIR/$NAME"
cp out/raydial.apk "$DIR/$NAME.apk"
cp out/raydial.apk "$DIR/$NAME/$NAME.apk"; cp tools/raydial.sh tools/raydial.ps1 LICENSE NOTICE.md "$DIR/$NAME/"
(cd "$DIR" && zip -qr "$NAME.zip" "$NAME" && rm -r "$NAME" && sha256sum "$NAME.apk" "$NAME.zip" | tee SHA256SUMS)
echo "Next: create the release v$VERSION on GitHub and attach the files from $DIR"
