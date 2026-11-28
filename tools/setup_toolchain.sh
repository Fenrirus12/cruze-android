#!/bin/bash
# Восстановить инструменты сборки после сброса песочницы: JDK 21, Android SDK 35, maven, Robolectric, ZXing, json.jar
set -x
export DEBIAN_FRONTEND=noninteractive
S=sudo; command -v sudo >/dev/null || S=
$S apt-get update -q >/dev/null 2>&1
$S apt-get install -y -q openjdk-21-jdk-headless maven unzip zip imagemagick >/dev/null 2>&1
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 PATH=/usr/lib/jvm/java-21-openjdk-amd64/bin:$PATH
SDK=/home/user/.cache/android-sdk
mkdir -p $SDK/cmdline-tools && cd $SDK/cmdline-tools
if [ ! -x latest/bin/sdkmanager ]; then
  curl -sSL -o ct.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
  unzip -q ct.zip && rm ct.zip && mv cmdline-tools latest
fi
yes | latest/bin/sdkmanager --sdk_root=$SDK --licenses >/dev/null 2>&1
latest/bin/sdkmanager --sdk_root=$SDK "platforms;android-35" "build-tools;35.0.0" >/dev/null 2>&1
mkdir -p /home/user/.cache/jlib
curl -sSL -o /home/user/.cache/jlib/json.jar https://repo1.maven.org/maven2/org/json/json/20240303/json-20240303.jar
curl -sSL -o /home/user/.cache/jlib/zxing-core.jar https://repo1.maven.org/maven2/com/google/zxing/core/3.5.3/core-3.5.3.jar
R=/home/user/.cache/robo; mkdir -p $R && cd $R
cat > pom.xml <<'EOF'
<project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion>
<groupId>t</groupId><artifactId>t</artifactId><version>1</version>
<repositories><repository><id>google</id><url>https://maven.google.com</url></repository></repositories>
<dependencies>
<dependency><groupId>org.robolectric</groupId><artifactId>robolectric</artifactId><version>4.14.1</version></dependency>
<dependency><groupId>junit</groupId><artifactId>junit</artifactId><version>4.13.2</version></dependency>
</dependencies></project>
EOF
mvn -q -B dependency:copy-dependencies -DoutputDirectory=lib >/dev/null 2>&1
cd lib && for f in *.aar; do [ -f "$f" ] || continue; unzip -o -q -j $f classes.jar -d /tmp/x && mv /tmp/x/classes.jar ${f%.aar}.jar; rm $f; done
ls $SDK/build-tools/35.0.0/aapt2 $SDK/platforms/android-35/android.jar /home/user/.cache/jlib/*.jar && ls $R/lib | wc -l
echo SETUP_DONE
