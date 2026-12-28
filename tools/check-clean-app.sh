#!/usr/bin/env bash
# An empty app that names the kit's files and nothing else of ours must build, debug and release.
# tools/check-clean-app.sh            takes the files this checkout builds
# tools/check-clean-app.sh <address>  takes the released files from that address
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
address=${1:-}
if [ -z "$address" ]; then
    "$root/gradlew" -p "$root" -q :consentkit:publishReleasePublicationToFilesRepository \
        -Pconsentkit.allowAwaitingOwner=ci
    address=$root/consentkit/build/maven
fi
version=$(sed -n 's/.*VERSION = "\([0-9.]*\)".*/\1/p' \
    "$root/consentkit/src/main/java/com/documarium/consent/ConsentKit.java")
app=$(mktemp -d)
trap 'rm -rf "$app"' EXIT
mkdir -p "$app/src/main/java/example"
cat > "$app/settings.gradle" <<END
pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositories {
        exclusiveContent {
            forRepository { maven { url = uri('$address') } }
            filter { includeGroup 'com.documarium' }
        }
        google()
        mavenCentral()
    }
}
rootProject.name = 'clean'
END
cat > "$app/build.gradle" <<END
plugins { id 'com.android.application' version '8.13.2' }
android {
    namespace 'example'
    compileSdk 36
    defaultConfig { applicationId 'example.clean'; minSdk 26; targetSdk 36 }
    compileOptions { sourceCompatibility JavaVersion.VERSION_11; targetCompatibility JavaVersion.VERSION_11 }
}
dependencies { implementation 'com.documarium:consent:$version' }
END
echo '<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application/></manifest>' \
    > "$app/src/main/AndroidManifest.xml"
cat > "$app/src/main/java/example/Uses.java" <<'END'
package example;

import android.app.Activity;
import com.documarium.consent.ConsentKit;
import com.documarium.consent.Purpose;

public final class Uses {
    public boolean ask(Activity activity) {
        ConsentKit.start(activity, "0000000000000000");
        ConsentKit.onChange(allowed -> {});
        ConsentKit.showIfNeeded(activity);
        ConsentKit.openChoices(activity);
        return ConsentKit.isAllowed(Purpose.ANALYTICS);
    }
}
END
[ -f "$root/local.properties" ] && cp "$root/local.properties" "$app/"
"$root/gradlew" -p "$app" -q ${1:+--refresh-dependencies} assembleDebug assembleRelease
echo "ok: a clean app builds with com.documarium:consent:$version"
