#!/bin/sh
set -eu

GRADLE_VERSION=8.14.3
GRADLE_USER_HOME=${GRADLE_USER_HOME:-"$HOME/.gradle"}
GRADLE_HOME="$GRADLE_USER_HOME/wrapper/dists/gradle-$GRADLE_VERSION-bin/local"
GRADLE="$GRADLE_HOME/gradle-$GRADLE_VERSION/bin/gradle"

if [ ! -x "$GRADLE" ]; then
    mkdir -p "$GRADLE_HOME"
    ZIP="$GRADLE_HOME/gradle-$GRADLE_VERSION-bin.zip"
    curl --fail --location --silent --show-error \
        "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" \
        --output "$ZIP"
    unzip -q -o "$ZIP" -d "$GRADLE_HOME"
    rm -f "$ZIP"
fi

exec "$GRADLE" "$@"
