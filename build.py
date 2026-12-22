from pathlib import Path
import hashlib
import json
import os
import re
import shutil
import subprocess as sp
import sys
import tempfile
import zipfile

base = Path(__file__).resolve().parent
os.chdir(base)

sdk_env = os.getenv("X300_ANDROID_SDK")
sign_env = os.getenv("X300_SIGN_DIR")
if not sdk_env:
    raise SystemExit("Please set X300_ANDROID_SDK to your Android SDK root (with build-tools/35.0.0 and platforms/android-35).")
if not sign_env:
    raise SystemExit("Please set X300_SIGN_DIR to the directory containing vcam_key.pk8 and vcam_cert.der.")

sdk = Path(sdk_env)
bt_root = sdk / "build-tools"
bt = bt_root / "35.0.0"
if not bt.is_dir():
    versions = sorted([p for p in bt_root.iterdir() if p.is_dir()], key=lambda p: [int(x) if x.isdigit() else x for x in p.name.split(".")], reverse=True)
    if not versions:
        raise SystemExit(f"No Android build-tools found under {bt_root}")
    bt = versions[0]
jar = sdk / "platforms/android-35/android.jar"
sign = Path(sign_env)
key_file = sign / "vcam_key.pk8"
cert_file = sign / "vcam_cert.der"
if not key_file.is_file() or not cert_file.is_file():
    raise SystemExit(f"Missing signing files in {sign}: vcam_key.pk8 / vcam_cert.der")

version = re.search(r'android:versionName="([\d.]+)', Path("AndroidManifest.xml").read_text(encoding="utf-8")).group(1)
dest = base / "dist" / f"X300-Pro-{version}.apk"
zipalign = bt / ("zipalign.exe" if sys.platform == "win32" else "zipalign")
aapt2 = bt / ("aapt2.exe" if sys.platform == "win32" else "aapt2")


def sha(f):
    return hashlib.sha256(Path(f).read_bytes()).hexdigest()


log = []


def run(*args):
    args = [str(x) for x in args]
    p = sp.run(args, stdout=sp.PIPE, stderr=sp.STDOUT)
    output = p.stdout.decode("utf-8", "replace")
    log.append({"argv": args, "status": p.returncode, "output": output})
    if p.returncode or "Verifies" in output or "PASS" in output:
        print(output)
    if p.returncode:
        raise SystemExit(p.returncode)


def verify(path):
    run("java", "-jar", bt / "lib/apksigner.jar", "verify", "--verbose", "--print-certs", path)
    run(zipalign, "-c", "-v", "4", path)


def java(src, where, api):
    run("javac", "-encoding", "UTF-8", "-source", "8", "-target", "8", "-Xlint:-options", "-classpath", api, "-d", where, *src)


(base / "dist").mkdir(exist_ok=True)
baseline = base / "baseline" / "module-2.2.apk"
if baseline.is_file():
    verify(baseline)

with tempfile.TemporaryDirectory(dir=base, prefix="compile-") as t:
    t = Path(t)
    classes = t / "main"
    stub = t / "stub"
    dex = t / "dex"
    for d in (stub, classes, dex, t / "gen"):
        d.mkdir()
    # Resources first: linking also writes R.java, which the UI uses to read res/values/tokens.xml.
    run(aapt2, "compile", "--dir", "res", "-o", t / "res.zip")
    run(aapt2, "link", "--manifest", "AndroidManifest.xml", "-I", jar, "-A", "assets", "--java", t / "gen", "-o", t / "base.apk", t / "res.zip")
    java(sorted(Path("stubs").rglob("*.java")), stub, jar)
    java(sorted(Path("src").glob("*.java")) + sorted(Path("contrib").glob("*.java")) + sorted((t / "gen").rglob("R.java")), classes, str(jar) + os.pathsep + str(stub))
    run("jar", "cf", t / "main.jar", "-C", classes, ".")
    run("jar", "cf", t / "stub.jar", "-C", stub, ".")
    run("java", "-cp", bt / "lib/d8.jar", "com.android.tools.r8.D8", "--min-api", "28", "--lib", jar, "--classpath", t / "stub.jar", "--output", dex, t / "main.jar")
    with zipfile.ZipFile(t / "base.apk", "a") as z:
        z.write(dex / "classes.dex", "classes.dex", compress_type=zipfile.ZIP_DEFLATED)
    run(zipalign, "-f", "4", t / "base.apk", t / "aligned.apk")
    run(
        "java", "-jar", bt / "lib/apksigner.jar", "sign",
        "--key", key_file, "--cert", cert_file,
        "--v1-signing-enabled", "true",
        "--v2-signing-enabled", "true",
        "--v3-signing-enabled", "true",
        "--v4-signing-enabled", "false",
        "--out", t / "out.apk", t / "aligned.apk",
    )
    verify(t / "out.apk")
    with zipfile.ZipFile(t / "out.apk") as z:
        assert z.testzip() is None
        assert z.read("assets/xposed_init").strip() == b"io.github.z905888415_beep.x300camerapro.HookEntry"
        assert not [n for n in z.namelist() if n.startswith(("assets/film/", "assets/paper/"))]
    shutil.copyfile(t / "out.apk", dest)

run(aapt2, "dump", "badging", dest)
Path("build.json").write_text(json.dumps(log, ensure_ascii=False, indent=1), encoding="utf-8")
print(dest, sha(dest), dest.stat().st_size)
