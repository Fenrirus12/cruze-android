#!/bin/bash
# Сборка APK без Gradle: aapt2 → javac → d8 → zipalign → apksigner
set -e
cd "$(dirname "$0")"
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export PATH=$JAVA_HOME/bin:$PATH
SDK=${ANDROID_SDK:-/home/user/.cache/android-sdk}
BT=$SDK/build-tools/35.0.0
JAR=$SDK/platforms/android-35/android.jar
B=/tmp/cruze-apk
ZX=libs/zxing-core.jar
[ -f $ZX ] || ZX=/home/user/.cache/jlib/zxing-core.jar
rm -rf $B && mkdir -p $B/res $B/gen $B/cls $B/dex

$BT/aapt2 compile --dir res -o $B/res/
$BT/aapt2 link -I $JAR --manifest AndroidManifest.xml -A app/assets \
    --min-sdk-version 24 --target-sdk-version 35 --version-code 6 --version-name 3.1 \
    --proguard $B/aapt_rules.pro -o $B/base.apk --java $B/gen $B/res/*.flat
javac -encoding UTF-8 --release 17 -nowarn -Xlint:-options -cp $JAR:$ZX -d $B/cls \
    $(find app/src $B/gen -name '*.java')
# R8 (из d8.jar): сжатие — из ZXing остаётся только распознавание QR. NO_R8=1 — собрать по-старому через d8.
if [ -z "$NO_R8" ]; then
  (cd $B/cls && zip -qr ../app.jar .)
  java -cp $BT/lib/d8.jar com.android.tools.r8.R8 --release --min-api 24 --lib $JAR --output $B/dex \
      --pg-conf proguard.pro --pg-conf $B/aapt_rules.pro $B/app.jar $ZX
else
  $BT/d8 --release --min-api 24 --lib $JAR --output $B/dex $(find $B/cls -name '*.class') $ZX
fi
cp $B/base.apk $B/unsigned.apk
(cd $B/dex && zip -q -j ../unsigned.apk classes.dex)
$BT/zipalign -f -p 4 $B/unsigned.apk $B/aligned.apk
if [ ! -f keystore.jks ]; then
  keytool -genkeypair -keystore keystore.jks -storepass moykruz -keypass moykruz -alias moykruz \
      -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Moy Kruz, O=Moy Kruz, C=RU" >/dev/null 2>&1
fi
$BT/apksigner sign --ks keystore.jks --ks-pass pass:moykruz --key-pass pass:moykruz --ks-key-alias moykruz \
    --v4-signing-enabled false --out MoyKruz.apk $B/aligned.apk
ls -l MoyKruz.apk
