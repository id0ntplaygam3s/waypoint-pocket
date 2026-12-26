#!/bin/sh
# Create the smoke-test AVD used by docs/testing.md (headless x86_64).
# Convention: one AVD per repo, "<repo>-smoke".
set -eu
NAME="${1:-waypoint-pocket-smoke}"
DEVICE="${2:-pixel_6}"
IMG="${3:-system-images;android-34;google_apis;x86_64}"
if avdmanager list avd 2>/dev/null | grep -q "Name: $NAME"; then
    echo "AVD $NAME already exists"
    exit 0
fi
echo no | avdmanager create avd -n "$NAME" -k "$IMG" -d "$DEVICE" --force
echo "Created AVD $NAME ($DEVICE, $IMG)"