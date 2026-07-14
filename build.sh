#!/usr/bin/env bash
set -euo pipefail
V=8.9
D="${HOME}/.bfj-gradle/gradle-${V}"
if [ ! -x "${D}/bin/gradle" ]; then
 mkdir -p "${HOME}/.bfj-gradle"
 curl -L --retry 3 "https://services.gradle.org/distributions/gradle-${V}-bin.zip" -o "${HOME}/.bfj-gradle/g.zip"
 unzip -q -o "${HOME}/.bfj-gradle/g.zip" -d "${HOME}/.bfj-gradle"
fi
echo "sdk.dir=${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}" > local.properties
exec "${D}/bin/gradle" "$@"
