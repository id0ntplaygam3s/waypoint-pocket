#!/bin/sh
# Generate the fixed debug keystore ONCE (docs/decisions.md D8). Never
# commit it: base64-encode it into the KEYSTORE_BASE64 GitHub Actions
# secret, and keep a local copy for local builds via keystore.properties.
#
#   sh scripts/gen-debug-keystore.sh [path]   (default: debug.keystore)
#
# The password/alias are the conventional Android debug values ("android"),
# not secrets - only the keystore file itself leaves this script.
set -eu
KS="${1:-debug.keystore}"
if [ -f "$KS" ]; then
    echo "$KS already exists - not regenerating (builds must keep one identity)" >&2
    exit 1
fi
keytool -genkeypair -v -keystore "$KS" \
    -alias android -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass android -keypass android \
    -dname "CN=Waypoint Pocket Debug, OU=Home, O=waypoint-pocket, L=Local, C=GB"
echo "Wrote $KS. Now:"
echo "  base64 -w0 $KS   -> gh secret set KEYSTORE_BASE64"
echo "  printf 'storeFile=%s\\nstorePassword=android\\nkeyAlias=android\\nkeyPassword=android\\n' \"$KS\" > keystore.properties"