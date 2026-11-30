"""Кладёшь в корень проекта (рядом с build.gradle) и запускаешь:

    python setup_and_build.py            # сборка (gradle build)
    python setup_and_build.py runClient  # запуск игры из исходников

Скрипт сам скачает JDK 21 и Gradle 8.10.2 в папку .tools (системная Java не меняется),
соберёт мод и запишет весь вывод в build_report.txt. Пришли мне этот файл (или блок ERRORS).
"""
import os, pathlib, platform, shutil, subprocess, sys, urllib.request, zipfile, tarfile

ROOT = pathlib.Path(__file__).resolve().parent
TOOLS = ROOT / ".tools"
IS_WIN = platform.system() == "Windows"
GRADLE_VER = "8.10.2"

if not (ROOT / "build.gradle").exists():
    sys.exit("Положи скрипт в корень проекта, рядом с build.gradle")
TOOLS.mkdir(exist_ok=True)


def download(url, dest):
    print(f"Скачиваю {url}")
    req = urllib.request.Request(url, headers={
        "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36",
        "Accept": "*/*",
    })
    with urllib.request.urlopen(req, timeout=60) as resp, open(dest, "wb") as f:
        total = int(resp.headers.get("Content-Length") or 0)
        done = 0
        while True:
            chunk = resp.read(1024 * 256)
            if not chunk:
                break
            f.write(chunk)
            done += len(chunk)
            if total:
                print(f"\r  {done * 100 // total}%", end="", flush=True)
    print()


def find_java_home(base):
    exe = "java.exe" if IS_WIN else "java"
    for p in base.rglob(exe):
        if p.parent.name == "bin":
            return p.parent.parent
    return None


def ensure_jdk():
    jdk_dir = TOOLS / "jdk21"
    home = find_java_home(jdk_dir) if jdk_dir.exists() else None
    if home:
        return home
    os_name = "windows" if IS_WIN else ("mac" if platform.system() == "Darwin" else "linux")
    arch = "aarch64" if platform.machine().lower() in ("arm64", "aarch64") else "x64"
    url = f"https://api.adoptium.net/v3/binary/latest/21/ga/{os_name}/{arch}/jdk/hotspot/normal/eclipse"
    archive = TOOLS / ("jdk21.zip" if IS_WIN else "jdk21.tar.gz")
    download(url, archive)
    jdk_dir.mkdir(exist_ok=True)
    if IS_WIN:
        zipfile.ZipFile(archive).extractall(jdk_dir)
    else:
        tarfile.open(archive).extractall(jdk_dir)
    archive.unlink()
    return find_java_home(jdk_dir)


def ensure_gradle():
    gdir = TOOLS / f"gradle-{GRADLE_VER}"
    if not gdir.exists():
        archive = TOOLS / "gradle.zip"
        download(f"https://services.gradle.org/distributions/gradle-{GRADLE_VER}-bin.zip", archive)
        zipfile.ZipFile(archive).extractall(TOOLS)
        archive.unlink()
    return gdir / "bin" / ("gradle.bat" if IS_WIN else "gradle")


def run(cmd, env):
    r = subprocess.run(cmd, cwd=ROOT, env=env, capture_output=True, text=True,
                       encoding="utf-8", errors="replace")
    return (r.stdout or "") + (r.stderr or ""), r.returncode


java_home = ensure_jdk()
gradle = ensure_gradle()
if not java_home or not gradle.exists():
    sys.exit("Не удалось подготовить JDK/Gradle — пришли вывод выше")

env = dict(os.environ)
env["JAVA_HOME"] = str(java_home)
env["PATH"] = str(java_home / "bin") + os.pathsep + env.get("PATH", "")

task = sys.argv[1] if len(sys.argv) > 1 else "build"
print(f"JAVA_HOME={java_home}\nЗапускаю gradle {task} (первый раз долго: качаются Minecraft и библиотеки)...")

java_out, _ = run([str(java_home / "bin" / ("java.exe" if IS_WIN else "java")), "-version"], env)
out, code = run([str(gradle), task, "--console=plain"], env)

errors = [l for l in out.splitlines()
          if "error:" in l or "FAILED" in l or "What went wrong" in l or "Could not" in l or "warning: [removal]" in l]
report = f"== JAVA ==\n{java_out}\n== TASK ==\n{task}\n== EXIT CODE ==\n{code}\n\n== ERRORS ==\n" + \
         "\n".join(errors) + "\n\n== FULL OUTPUT ==\n" + out
(ROOT / "build_report.txt").write_text(report, encoding="utf-8")

print("exit code:", code)
print("\n".join(errors[:40]) or "ошибок в выводе не найдено")
if code == 0 and task == "build":
    print("\nГотово: build/libs/bedlam-0.1.0.jar")
print("\nПолный отчёт: build_report.txt")
