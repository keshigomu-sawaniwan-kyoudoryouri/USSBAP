#!/bin/bash
export SWIFT_HOME=/home/jinto/swift-6.4.3-RELEASE-ubuntu24.04
export PATH=$SWIFT_HOME/usr/bin:/home/jinto/skip-tool/skip.artifactbundle/x86_64-swift-linux-musl:$PATH
export LD_LIBRARY_PATH=$SWIFT_HOME/usr/lib:$LD_LIBRARY_PATH
CK=/home/jinto/skip-checkouts
OUT=/home/jinto/skip-ussbap/outputs/ussbapkit/skipstone
cd /home/jinto/skip-ussbap
skip skipstone \
  --project Sources/USSBAPKit \
  --skip-folder Sources/USSBAPKit/Skip \
  --sourcehash $OUT/.USSBAPKit.sourcehash \
  --output-folder $OUT/USSBAPKit/src/main \
  --module-root $OUT/USSBAPKit \
  --module USSBAPKit:/home/jinto/skip-ussbap/Sources/USSBAPKit \
  --module SkipUnit:$CK/skip-unit/Sources/SkipUnit \
  --link SkipUnit:../../runtime/skip-unit/SkipUnit/destination/skipstone/SkipUnit \
  --module SkipLib:$CK/skip-lib/Sources/SkipLib \
  --link SkipLib:../../runtime/skip-lib/SkipLib/destination/skipstone/SkipLib \
  --module SkipModel:$CK/skip-model/Sources/SkipModel \
  --link SkipModel:../../runtime/skip-model/SkipModel/destination/skipstone/SkipModel \
  --module SkipFoundation:$CK/skip-foundation/Sources/SkipFoundation \
  --link SkipFoundation:../../runtime/skip-foundation/SkipFoundation/destination/skipstone/SkipFoundation \
  --module SkipUI:$CK/skip-ui/Sources/SkipUI \
  --link SkipUI:../../runtime/skip-ui/SkipUI/destination/skipstone/SkipUI \
  --dependency SkipUnit:skip-unit:$CK/skip-unit \
  --dependency SkipLib:skip-lib:$CK/skip-lib \
  --dependency SkipModel:skip-model:$CK/skip-model \
  --dependency SkipFoundation:skip-foundation:$CK/skip-foundation \
  --dependency SkipUI:skip-ui:$CK/skip-ui \
  --dependency skip:skip:$CK/skip \
  -M "$@"
STATUS=$?

# post-transpile patches (skipstone regenerates these each run)
chmod +w "$OUT/settings.gradle.kts" "$OUT/gradle.properties" "$OUT/gradle/wrapper/gradle-wrapper.properties" 2>/dev/null
sed -i 's/version("android-sdk-compile", "37")/version("android-sdk-compile", "36")/' "$OUT/settings.gradle.kts"
printf 'sdk.dir=/home/jinto/android-sdk\n' > "$OUT/local.properties"
grep -q "org.gradle.java.home" "$OUT/gradle.properties" || printf 'org.gradle.java.home=/home/jinto/toolchains/jdk17\n' >> "$OUT/gradle.properties"
sed -i 's/gradle-9.0.0-bin.zip/gradle-9.4.1-bin.zip/' "$OUT/gradle/wrapper/gradle-wrapper.properties" 2>/dev/null
exit $STATUS
