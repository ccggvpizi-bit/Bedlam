"""Собирает мод и сохраняет весь вывод в build_report.txt.
Запуск:  python build_report.py
Потом пришли мне содержимое build_report.txt (или только блок ERRORS)."""
import pathlib, platform, subprocess, shutil

root = pathlib.Path(__file__).resolve().parent
is_win = platform.system() == "Windows"
wrapper = root / ("gradlew.bat" if is_win else "gradlew")
cmd = [str(wrapper)] if wrapper.exists() else [shutil.which("gradle") or "gradle"]
cmd += ["build", "--console=plain"]

def run(c):
    try:
        r = subprocess.run(c, cwd=root, capture_output=True, text=True, encoding="utf-8", errors="replace")
        return (r.stdout or "") + (r.stderr or ""), r.returncode
    except FileNotFoundError as e:
        return f"NOT FOUND: {e}", -1

java_out, _ = run(["java", "-version"])
build_out, code = run(cmd)

errors = [l for l in build_out.splitlines()
          if "error:" in l or "FAILED" in l or "What went wrong" in l or "Could not" in l]

report = f"== JAVA ==\n{java_out}\n== CMD ==\n{' '.join(cmd)}\n== EXIT CODE ==\n{code}\n"
report += "\n== ERRORS ==\n" + "\n".join(errors) + "\n\n== FULL OUTPUT ==\n" + build_out
(root / "build_report.txt").write_text(report, encoding="utf-8")

print("exit code:", code)
print("\n".join(errors[:40]) or "ошибок в выводе не найдено")
print("\nПолный отчёт: build_report.txt")
