"""Сборка APK без Gradle: python build.py -> SoftAlarm.apk"""
import glob, os, shutil, subprocess, zipfile
R = os.path.dirname(os.path.abspath(__file__)); T = os.path.join(R, "tools"); O = os.path.join(R, "build")
BT = os.path.join(T, "sdk", "build-tools", "35.0.1"); JAR = os.path.join(T, "sdk", "platforms", "android-35", "android.jar")
J = os.path.join(T, "jdk", "bin"); APP = os.path.join(R, "app"); KEY = os.path.join(R, "softalarm.keystore")
os.environ["JAVA_HOME"] = os.path.join(T, "jdk")
def run(*a): subprocess.run([str(x) for x in a], check=True)
shutil.rmtree(O, ignore_errors=True)
for d in ("gen", "cls", "dex"): os.makedirs(os.path.join(O, d))
p = lambda *a: os.path.join(O, *a)
run(BT + "/aapt2.exe", "compile", "--dir", APP + "/res", "-o", p("res.zip"))
run(BT + "/aapt2.exe", "link", "-o", p("a.apk"), "-I", JAR, "--manifest", APP + "/AndroidManifest.xml", "--java", p("gen"),
    "--min-sdk-version", 26, "--target-sdk-version", 35, "--version-code", 2, "--version-name", "1.1", "-0", ".flac", "-0", ".ogg", p("res.zip"))
src = glob.glob(APP + "/src/**/*.java", recursive=True) + glob.glob(p("gen") + "/**/*.java", recursive=True)
run(J + "/javac.exe", "-encoding", "UTF-8", "-nowarn", "-source", 11, "-target", 11, "-classpath", JAR, "-d", p("cls"), *src)
run(J + "/java.exe", "-cp", BT + "/lib/d8.jar", "com.android.tools.r8.D8", "--release", "--min-api", 26, "--lib", JAR, "--output", p("dex"),
    *glob.glob(p("cls") + "/**/*.class", recursive=True))
with zipfile.ZipFile(p("a.apk"), "a", zipfile.ZIP_DEFLATED) as z: z.write(p("dex", "classes.dex"), "classes.dex")
run(BT + "/zipalign.exe", "-f", "-p", 4, p("a.apk"), p("b.apk"))
if not os.path.exists(KEY):
    run(J + "/keytool.exe", "-genkeypair", "-keystore", KEY, "-storepass", "softalarm", "-alias", "k", "-keyalg", "RSA", "-keysize", 2048,
        "-validity", 20000, "-dname", "CN=SoftAlarm")
run(J + "/java.exe", "-jar", BT + "/lib/apksigner.jar", "sign", "--ks", KEY, "--ks-pass", "pass:softalarm", "--out", os.path.join(R, "SoftAlarm.apk"), p("b.apk"))
print("OK", os.path.getsize(os.path.join(R, "SoftAlarm.apk")) // 1024, "KB")
