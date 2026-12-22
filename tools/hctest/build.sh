set -e; cd /c/SoftAlarm/tools; S=sdk/build-tools/35.0.1; J=sdk/platforms/android-35/android.jar; O=../build/hct; rm -rf $O; mkdir -p $O/c $O/d; export JAVA_HOME='C:\SoftAlarm\tools\jdk'
$S/aapt2 link -o $O/a.apk -I $J --manifest hctest/AndroidManifest.xml --min-sdk-version 34 --target-sdk-version 35
jdk/bin/javac -encoding UTF-8 -nowarn -source 11 -target 11 -classpath $J -d $O/c hctest/T.java
jdk/bin/java -cp $S/lib/d8.jar com.android.tools.r8.D8 --min-api 34 --lib $J --output $O/d $O/c/ru/hctest/*.class
(cd $O && /c/Windows/System32/tar.exe --version >/dev/null; python -c "import zipfile;z=zipfile.ZipFile('a.apk','a');z.write('d/classes.dex','classes.dex')")
$S/zipalign -f 4 $O/a.apk $O/b.apk; jdk/bin/java -jar $S/lib/apksigner.jar sign --ks ../softalarm.keystore --ks-pass pass:softalarm --out $O/t.apk $O/b.apk
