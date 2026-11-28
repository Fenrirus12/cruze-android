#!/bin/bash
# Дымовой тест интерфейса под Robolectric (после ./build.sh). Нужны jar-ы Robolectric в ~/.cache/robo/lib.
set -e
cd "$(dirname "$0")/.."
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export PATH=$JAVA_HOME/bin:$PATH
P=$(pwd)
JAR=/home/user/.cache/android-sdk/platforms/android-35/android.jar
LIB=$(ls /home/user/.cache/robo/lib/*.jar | tr '\n' ':')
T=/tmp/cruze-test
rm -rf $T && mkdir -p $T/cls $T/cfg/com/android/tools
cat > $T/cfg/com/android/tools/test_config.properties <<EOF
android_merged_manifest=$P/AndroidManifest.xml
android_merged_assets=$P/app/assets
android_resource_apk=/tmp/cruze-apk/base.apk
android_custom_package=ru.moykruz.app
EOF
javac -encoding UTF-8 -nowarn -cp "$JAR:$LIB:/tmp/cruze-apk/cls:$P/libs/zxing-core.jar" -d $T/cls tools/UiSmoke.java
java -Xmx1200m -Dshots=${SHOTS:-/tmp/shots} -Drobolectric.logging=stdout -Dstdout.encoding=UTF-8 \
    -cp "$T/cfg:$T/cls:/tmp/cruze-apk/cls:$P/libs/zxing-core.jar:$LIB:$JAR" org.junit.runner.JUnitCore ru.moykruz.app.UiSmoke
