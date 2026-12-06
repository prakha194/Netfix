#!/bin/bash
# Netlifox build: no Gradle, no internet, just the Android CLI tools.
set -e
TC=${TC:-/scratch/work/tc}
BT=$TC/bt/android-14
AJ=$TC/plat/android-34/android.jar
J=$TC/jdk/bin
cd "$(dirname "$0")"

rm -rf build && mkdir -p build/gen build/obj build/dex

# stage assets: inline shellfix.js so the page never has to fetch it
rm -rf build/assets && cp -r assets build/assets
python3 - <<'INLINE'
import os
if not os.path.exists("build/assets/www/index.html"):
    print("no bundled site in assets/www - skipping inline")
    raise SystemExit(0)
html = open("build/assets/www/index.html", encoding="utf-8").read()
for src, tag in (("shellfix.js", "nl-shellfix-inline"), ("profiles.js", "nl-profiles-inline")):
    js = open("assets/www/" + src, encoding="utf-8").read()
    html = html.replace('<script src="%s"></script>' % src,
                        '<script id="%s">\n%s\n</script>' % (tag, js))
open("build/assets/www/index.html", "w", encoding="utf-8").write(html)
print("inlined:", "nl-shellfix-inline" in html, "nl-profiles-inline" in html)
INLINE

$BT/aapt2 compile --dir res -o build/res.zip
$BT/aapt2 link -o build/unsigned.apk -I $AJ --manifest AndroidManifest.xml \
  --java build/gen --min-sdk-version 24 --target-sdk-version 34 \
  --version-code 33 --version-name 3.7 -A build/assets --auto-add-overlay build/res.zip

$J/javac -source 8 -target 8 -nowarn -encoding UTF-8 -classpath $AJ -d build/obj \
  $(find src build/gen -name "*.java")

$J/java -Xmx768m -cp $BT/lib/d8.jar com.android.tools.r8.D8 \
  --lib $AJ --min-api 24 --output build/dex $(find build/obj -name "*.class")

(cd build/dex && zip -q -j ../unsigned.apk classes.dex)
$BT/zipalign -f -p 4 build/unsigned.apk build/aligned.apk

$J/java -Xmx256m -cp $BT/lib/apksigner.jar com.android.apksigner.ApkSignerTool sign \
  --ks release.keystore --ks-key-alias netlifox \
  --ks-pass pass:"$KEYSTORE_PASS" --key-pass pass:"$KEYSTORE_PASS" \
  --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --out build/app-release.apk build/aligned.apk

$J/java -Xmx256m -cp $BT/lib/apksigner.jar com.android.apksigner.ApkSignerTool verify build/app-release.apk
ls -lh build/app-release.apk
