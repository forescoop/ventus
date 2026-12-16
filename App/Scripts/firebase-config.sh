#!/bin/sh
set -eu

APP_DIR="$(cd "$(dirname "$0")/.." && pwd)"
TEMPLATE="$APP_DIR/Scripts/GoogleService-Info.template.plist"
PLACEHOLDER="AIzaSyPlaceholderForBuildsWithoutAKey00"

KEY="${FIREBASE_IOS_API_KEY:-}"
if [ -z "$KEY" ] && [ -z "${CI:-}" ] && command -v security >/dev/null 2>&1; then
    KEY="$(security find-generic-password -s ventus-firebase-ios-api-key -w 2>/dev/null || true)"
fi

write() {
    dir="$1" bundle="$2" app="$3"
    target="$APP_DIR/$dir/GoogleService-Info.plist"
    if [ -z "$KEY" ] && [ -f "$target" ] && ! grep -q "$PLACEHOLDER" "$target"; then
        return
    fi
    sed -e "s#__API_KEY__#${KEY:-$PLACEHOLDER}#" -e "s#__BUNDLE_ID__#$bundle#" -e "s#__GOOGLE_APP_ID__#$app#" "$TEMPLATE" > "$target"
}

write Ventus org.forescoop.iOSnowatch 1:219210080593:ios:88e0a95124b06695157370
write VentusMacOS org.forescoop.iOSnowatch 1:219210080593:ios:88e0a95124b06695157370
write VentusTVOS org.forescoop.iOSnowatch 1:219210080593:ios:88e0a95124b06695157370
write VentusWatchOnly org.forescoop.iOSnowatch.ForescoopWatchOnly 1:219210080593:ios:958a8eb21ccf0a0a157370

if [ -z "$KEY" ]; then
    echo "Firebase: no FIREBASE_IOS_API_KEY or keychain item ventus-firebase-ios-api-key; existing GoogleService-Info.plist files kept, missing ones use a placeholder key."
fi
