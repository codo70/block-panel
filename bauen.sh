#!/bin/bash
# Baut block-panel.apk. Der Schluessel ~/android-build/block.p12 muss erhalten bleiben, sonst gehen keine Updates.
set -e; cd "$(dirname "$0")"; B=~/android-build; export JAVA_HOME=$B/jdk PATH=$B/jdk/bin:$PATH; BT=$(ls -d $B/bt/*/); J=$(ls $B/pf/*/android.jar)
O=$(mktemp -d); trap 'rm -rf "$O"' EXIT
$BT/aapt2 compile --dir res -o $O/res.zip; $BT/aapt2 link -I $J --manifest AndroidManifest.xml -o $O/a.apk $O/res.zip
mkdir $O/k; javac -nowarn -source 8 -target 8 -encoding UTF-8 -classpath $J:$BT/core-lambda-stubs.jar -d $O/k src/local/blockpanel/*.java
$BT/d8 --release --min-api 26 --lib $J --output $O $(find $O/k -name '*.class'); (cd $O && python3 -c "import zipfile;zipfile.ZipFile('a.apk','a',zipfile.ZIP_DEFLATED).write('classes.dex')")
[ -f $B/block.pw ] || (umask 077; python3 -c "import secrets;print(secrets.token_hex(16))" > $B/block.pw)
[ -f $B/block.p12 ] || keytool -genkeypair -keystore $B/block.p12 -storetype PKCS12 -storepass:file $B/block.pw -alias k -keyalg RSA -keysize 2048 -validity 20000 -dname CN=blockpanel
$BT/zipalign -f 4 $O/a.apk $O/b.apk; $BT/apksigner sign --ks $B/block.p12 --ks-pass file:$B/block.pw --out block-panel.apk $O/b.apk; rm -f block-panel.apk.idsig
$BT/apksigner verify --verbose block-panel.apk | head -4; ls -l block-panel.apk
