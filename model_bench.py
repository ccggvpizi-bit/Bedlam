#!/usr/bin/env python3
"""
model_bench.py — проверка локальной модели (LM Studio) на реальных задачах нашего мода.

Для каждой из 5 задач скрипт просит модель написать новый ивент, компилирует его в отдельной песочнице
(.bench_work, ваш настоящий проект не трогается) и, если есть ошибки, отдаёт их модели на исправление —
ровно так, как будет работать "второй сотрудник". В конце — отчёт bench_report.md.

Запуск (из корня проекта, рядом с build.gradle):
    python model_bench.py --list                      # какие модели видит LM Studio
    python model_bench.py                             # тест загруженной модели
    python model_bench.py --model <id>                # тест конкретной модели
    python model_bench.py --model <id1> --model <id2> # несколько моделей подряд
    python model_bench.py --tasks T1,T3 --attempts 2  # только часть задач / меньше попыток
    python model_bench.py --review                    # + ревью: модель сверяет код с ТЗ, чинит баги; guard отсекает регрессии
    python model_bench.py --model A --review --reviewer B   # разработчик A, ревью и guard делает модель B

После прогона отправь мне ОДИН файл: bench_digest.md (там итог, ревью и финальный код по каждой задаче).

Нужны: запущенный сервер LM Studio (вкладка Developer -> Start Server) и собранные ранее .tools
(их создаёт setup_and_build.py). Только стандартная библиотека Python.
"""
import argparse
import datetime
import json
import os
import pathlib
import platform
import re
import shutil
import subprocess
import sys
import time
import urllib.error
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parent
TOOLS = ROOT / ".tools"
WORK = ROOT / ".bench_work" / "project"
RUNS = ROOT / "bench_runs"
REPORT = ROOT / "bench_report.md"
IS_WIN = platform.system() == "Windows"
EVENT_DIR = "src/main/java/dev/bedlam/event/impl"

try:
    sys.stdout.reconfigure(encoding="utf-8")
except Exception:
    pass

# ----------------------------------------------------------------------------------------------- задачи

TASKS = [
    {
        "id": "T1", "name": "Тыквенный град (лёгкая)", "cls": "BenchPumpkinHailEvent",
        "spec": """Event "Pumpkin hail". Duration 20 seconds (400 ticks).
Every 4 ticks, for every player who can see the sky (level.canSeeSky(player.blockPosition())),
pick a spot 2..12 blocks from the player with Spawns.surfaceAround(level, player.blockPosition(), 2, 12)
(it may return null -> skip) and drop one ItemEntity with 1..3 carved pumpkins (Items.CARVED_PUMPKIN)
at x+0.5, player.getY()+25, z+0.5.
Title (Russian): ТЫКВЕННЫЙ ГРАД, orange (GOLD) and bold. Subtitle (Russian): one short funny line.""",
    },
    {
        "id": "T2", "name": "Свечение (лёгкая-средняя)", "cls": "BenchGlowEvent",
        "spec": """Event "Glow". Duration 40 seconds (800 ticks).
Every 40 ticks: for every player, every LivingEntity within 40 blocks of the player
(level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(40))) gets the "glowing"
effect for 100 ticks via Fx.give, and the player gets "night_vision" for 400 ticks.
In onEnd remove "glowing" and "night_vision" from all players (Fx.clear).
Title (Russian): ВСЁ СВЕТИТСЯ, light purple and bold. Subtitle (Russian): one short line.""",
    },
    {
        "id": "T3", "name": "Рой пауков (средняя)", "cls": "BenchSpiderSwarmEvent",
        "spec": """Event "Spider swarm". Duration 45 seconds (900 ticks).
In onStart and then every 100 ticks (use age % 100 == 0 in onTick), for each player spawn 3 cave spiders
(EntityType.CAVE_SPIDER) at a spot 8..16 blocks away (Spawns.surfaceAround -> null means skip;
Spawns.spawn returns the entity or null). Keep all spawned spiders in a List<Entity>.
Never have more than 30 living spiders in the list (remove dead ones each tick; skip spawning when at the cap).
In onEnd discard every still-alive spider and show Spawns.puff at its position.
Title (Russian): ПАУЧЬЕ ГНЕЗДО, dark red and bold. Subtitle (Russian): one short line.""",
    },
    {
        "id": "T4", "name": "Магма под ногами (сложная)", "cls": "BenchMagmaFloorEvent",
        "spec": """Event "Magma floor". Duration 30 seconds (600 ticks).
Every 10 ticks, for each player that is on the ground (player.onGround()), take the block directly below
the player's feet and its 8 horizontal neighbours (same y). Turn each of them into Blocks.MAGMA_BLOCK
if it is not air, has an empty fluid state, has no block entity and its destroy speed is >= 0
(state.getDestroySpeed(level, pos) >= 0). Before changing a block, remember its ORIGINAL state in a
LinkedHashMap<BlockPos, BlockState> (use pos.immutable() as key and putIfAbsent so the first original wins).
In onEnd restore all remembered blocks with level.setBlock(pos, originalState, Block.UPDATE_CLIENTS)
and clear the map. Every 200 ticks show every player an action-bar warning in Russian
(player.displayClientMessage(Component, true)).
Title (Russian): ПОЛ — ЭТО ЛАВА, red and bold. Subtitle (Russian): one short line.""",
    },
    {
        "id": "T5", "name": "Слизневый король (сложная)", "cls": "BenchSlimeKingEvent",
        "spec": """Event "Slime king" with a boss fight.
onStart: pick a random player, try up to 10 times to get a spot 20..30 blocks away with Spawns.surfaceAround
(skip nulls); if none found return false. Spawn a Slime (EntityType.SLIME) there with Spawns.spawn, call
slime.setSize(8, true), set Attributes.MAX_HEALTH base value to 150.0 and then slime.setHealth(150.0F),
set a visible custom name "Слизневый король" (Component, GREEN). Keep the slime in a field. Return true.
Duration: the event field `endAge` (int, initially 20*120) is returned by durationTicks().
onTick(ctx, age): if the slime is no longer alive and the reward was not given yet: give the reward once:
at the slime's last known position spawn ItemEntity with 8 slime blocks (Items.SLIME_BLOCK) and another with
2 diamonds (Items.DIAMOND), award ExperienceOrb.award(level, new Vec3(x, y, z), 150), send every player an
action-bar message in Russian, and set endAge = age + 100 (so the event ends 5 seconds later).
Remember the slime's position every tick while it is alive.
onEnd: if the slime is still alive, show Spawns.puff and discard it.
Title (Russian): СЛИЗНЕВЫЙ КОРОЛЬ, green and bold. Subtitle (Russian): one short line.""",
    },
]

EXAMPLE_FILES = [
    "src/main/java/dev/bedlam/event/BedlamEvent.java",
    "src/main/java/dev/bedlam/event/EventContext.java",
    "src/main/java/dev/bedlam/util/Spawns.java",
    "src/main/java/dev/bedlam/util/Fx.java",
    EVENT_DIR + "/ZeroGravityEvent.java",
    EVENT_DIR + "/LootRainEvent.java",
]

RULES = """You write Java for a Minecraft 1.21.1 Fabric mod (Mojang mappings, Java 21). You are a precise engineer.

HARD RULES
- Answer with ONE complete Java file inside a single ```java code block and nothing else (no explanations).
- First line: `package dev.bedlam.event.impl;`. The class must be `public class <GivenName> extends BedlamEvent`.
- Include ALL imports. Only import classes that really exist in Minecraft 1.21.1 / Java. Do not invent APIs.
- Randomness: ctx.random() (net.minecraft.util.RandomSource). Never java.util.Random.
- ctx.level() is the ServerLevel, ctx.players() is a fresh List<ServerPlayer>, ctx.server() is the MinecraftServer.
- Effects ONLY through Fx.give(entity, "effect_id", ticks, amplifier) and Fx.clear(entity, "effect_id").
  Ids look like: speed, slowness, glowing, night_vision, jump_boost, slow_falling, fire_resistance, nausea.
- Spawn entities ONLY with Spawns.spawn(level, EntityType.X, x, y, z) (returns the entity or null).
- Everything the event changes in the world must be restored in onEnd().
- All player-visible text is Russian. Titles: Component.literal("...").withStyle(ChatFormatting.X, ChatFormatting.BOLD).
- If unsure about an API, use the simplest well-known vanilla method instead of guessing.

KNOWN-GOOD API FACTS (1.21.1, Mojang names)
- Entity.moveTo(x, y, z, yaw, pitch); Entity.discard(); Entity.getX()/getY()/getZ(); Entity.blockPosition().
- LivingEntity.getAttribute(Attributes.MAX_HEALTH).setBaseValue(v); LivingEntity.setHealth(float); setCustomName(Component); setCustomNameVisible(true).
- ServerLevel.sendParticles(ParticleTypes.X, x, y, z, count, dx, dy, dz, speed); ServerLevel.getEntitiesOfClass(Class, AABB).
- level.setBlock(pos, state, Block.UPDATE_CLIENTS); level.getBlockState(pos); state.isAir(); state.getFluidState().isEmpty(); state.hasBlockEntity().
- ServerPlayer.displayClientMessage(Component, true) shows an action-bar message.
- new ItemEntity(level, x, y, z, new ItemStack(Items.X, count)); level.addFreshEntity(entity).
- ExperienceOrb.award(ServerLevel, Vec3, int).
- Slime.setSize(int, boolean). EntityType.CAVE_SPIDER, EntityType.SLIME exist.
"""


def read_rel(rel):
    return (ROOT / rel).read_text(encoding="utf-8")


def build_system_prompt():
    parts = [RULES, "\nPROJECT SOURCES (for reference and style):\n"]
    for rel in EXAMPLE_FILES:
        parts.append(f"\n// ===== {rel} =====\n{read_rel(rel)}")
    return "\n".join(parts)


def task_prompt(task):
    return (f"Write the event class `{task['cls']}`.\n\nSPECIFICATION:\n{task['spec']}\n\n"
            f"Remember: one ```java block, package dev.bedlam.event.impl, class name exactly {task['cls']}.")


def repair_prompt(task, code, errors):
    return (f"Your previous version of `{task['cls']}` did not compile.\n\nSPECIFICATION:\n{task['spec']}\n\n"
            f"YOUR PREVIOUS CODE:\n```java\n{code}```\n\nCOMPILER ERRORS:\n{errors}\n\n"
            "Fix ALL errors. If a method or class does not exist, replace it with a real vanilla 1.21.1 API "
            "or a simpler approach. Return the COMPLETE corrected file in one ```java block, no explanations.")


def review_prompt(task, code):
    return (f"Review `{task['cls']}` against its specification. The code already compiles, but may still violate the spec "
            f"(inverted conditions, a missing requirement, a requirement that can never trigger, wrong order, cap not respected).\n\n"
            f"SPECIFICATION:\n{task['spec']}\n\nCODE:\n```java\n{code}```\n\n"
            "Be CONSERVATIVE. Read the spec literally. Do NOT call something a bug unless you can name the exact spec sentence "
            "AND quote the exact code line that violates it. Things the spec does not mention are NOT bugs. "
            "Never 'fix' behaviour that already matches the spec.\n"
            "Output format:\n"
            "VERDICT: OK   or   VERDICT: BUGS\n"
            "then one line per requirement: `<requirement> -> OK` or `<requirement> -> BUG: <why> | code: <quoted line>`.\n"
            "If (and only if) there are real bugs, finally output the COMPLETE corrected file in one ```java block, "
            "changing as little as possible. If there are no bugs, output no code.")


def guard_prompt(task, orig, fixed):
    return (f"Two versions of `{task['cls']}` exist. Decide which one satisfies the specification better.\n\n"
            f"SPECIFICATION:\n{task['spec']}\n\nVERSION ORIGINAL:\n```java\n{orig}```\n\n"
            f"VERSION FIXED:\n```java\n{fixed}```\n\n"
            "For each requirement in the specification write one line: `<requirement> -> ORIGINAL ok/bad, FIXED ok/bad`. "
            "Pay special attention to which blocks / entities / conditions each version acts on: a 'fix' that changes WHAT the event "
            "does (e.g. a different block position) is a regression unless the spec asks for it.\n"
            "Finish with exactly one line: `VERDICT: FIXED` (fixed is clearly better), `VERDICT: ORIGINAL` (original better) "
            "or `VERDICT: SAME`. No code.")


# ----------------------------------------------------------------------------------------------- LM Studio

def api_get(base, path, timeout=30):
    req = urllib.request.Request(base + path, headers={"Authorization": "Bearer lm-studio"})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        return json.load(r)


def list_models(base):
    data = api_get(base, "/models")
    return [m["id"] for m in data.get("data", [])]


def chat(base, model, system, user, temperature, max_tokens, timeout):
    body = json.dumps({
        "model": model,
        "messages": [{"role": "system", "content": system}, {"role": "user", "content": user}],
        "temperature": temperature, "max_tokens": max_tokens, "stream": False,
    }).encode("utf-8")
    req = urllib.request.Request(base + "/chat/completions", data=body, headers={
        "Content-Type": "application/json", "Authorization": "Bearer lm-studio"})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        data = json.load(r)
    text = data["choices"][0]["message"].get("content") or ""
    usage = data.get("usage") or {}
    return text, int(usage.get("completion_tokens") or 0)


def extract_java(text):
    text = re.sub(r"<think>.*?</think>", "", text, flags=re.S)
    blocks = re.findall(r"```(?:java)?[ \t]*\n(.*?)```", text, flags=re.S)
    if blocks:
        return max(blocks, key=len).strip() + "\n"
    m = re.search(r"```(?:java)?[ \t]*\n(.*)$", text, flags=re.S)   # блок не закрыт (ответ оборвался)
    if m:
        return m.group(1).strip() + "\n"
    m = re.search(r"(package\s+dev\.bedlam.*)", text, flags=re.S)
    return m.group(1).strip() + "\n" if m else None


def structure_ok(code, cls):
    return bool(re.search(r"class\s+" + re.escape(cls) + r"\s+extends\s+BedlamEvent", code)
                and "title()" in code and "subtitle()" in code and "durationTicks()" in code
                and code.lstrip().startswith("package dev.bedlam.event.impl;"))


# ----------------------------------------------------------------------------------------------- Gradle

def find_env():
    java_home = None
    jdk = TOOLS / "jdk21"
    if jdk.exists():
        exe = "java.exe" if IS_WIN else "java"
        for p in jdk.rglob(exe):
            if p.parent.name == "bin":
                java_home = p.parent.parent
                break
    g = TOOLS / "gradle-8.10.2" / "bin" / ("gradle.bat" if IS_WIN else "gradle")
    gradle = str(g) if g.exists() else shutil.which("gradle")
    env = dict(os.environ)
    if java_home:
        env["JAVA_HOME"] = str(java_home)
        env["PATH"] = str(java_home / "bin") + os.pathsep + env.get("PATH", "")
    return gradle, env


def sync_sandbox():
    WORK.mkdir(parents=True, exist_ok=True)
    for name in ("build.gradle", "gradle.properties", "settings.gradle"):
        shutil.copy2(ROOT / name, WORK / name)
    dst = WORK / "src"
    if dst.exists():
        shutil.rmtree(dst)
    shutil.copytree(ROOT / "src", dst)


def compile_sandbox(gradle, env):
    t = time.time()
    try:
        r = subprocess.run([gradle, "-p", str(WORK), "compileJava", "--console=plain"], env=env,
                           capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=3600)
        out = (r.stdout or "") + (r.stderr or "")
        ok = r.returncode == 0
    except FileNotFoundError as e:
        out, ok = f"Gradle не найден: {e}", False
    except subprocess.TimeoutExpired:
        out, ok = "Gradle: таймаут", False
    return ok, out, time.time() - t


def parse_errors(output, limit=12):
    """Ошибки javac целиком: строка ошибки, исходная строка, стрелка и (важно!) 'symbol:' / 'location:'."""
    lines = output.splitlines()
    errs = []
    for i, line in enumerate(lines):
        if ": error:" not in line:
            continue
        chunk = [line]
        j = i + 1
        while j < len(lines) and len(chunk) < 7:
            nxt = lines[j]
            if ": error:" in nxt or re.match(r"\s*\d+ errors?\s*$", nxt) or nxt.startswith(("FAILURE", "* ", "> Task")):
                break
            chunk.append(nxt)
            j += 1
        errs.append("\n".join(l.rstrip() for l in chunk))
        if len(errs) >= limit:
            break
    if not errs:
        tail = [l for l in lines if l.strip()][-15:]
        return "\n".join(tail)
    return "\n\n".join(errs).replace(str(WORK) + os.sep, "")


# ----------------------------------------------------------------------------------------------- прогон

def safe_name(s):
    return re.sub(r"[^A-Za-z0-9._-]+", "_", s)[:80]


def run_task(args, base, model, system, task, gradle, env, run_dir):
    tdir = run_dir / task["id"]
    tdir.mkdir(parents=True, exist_ok=True)
    target = WORK / EVENT_DIR / (task["cls"] + ".java")
    res = {"id": task["id"], "name": task["name"], "passed": False, "attempts": 0, "first_try": False,
           "gen_s": 0.0, "build_s": 0.0, "tokens": 0, "structure": False, "error": "",
           "review": "-", "review_notes": "", "_code": ""}
    user = task_prompt(task)
    code = None
    for attempt in range(1, args.attempts + 1):
        res["attempts"] = attempt
        print(f"  [{task['id']}] попытка {attempt}/{args.attempts}: генерация...", flush=True)
        t = time.time()
        try:
            text, toks = chat(base, model, system, user, args.temperature, args.max_tokens, args.timeout)
        except urllib.error.HTTPError as e:
            body = e.read().decode("utf-8", "replace")[:500]
            print(f"  ! LM Studio вернул ошибку {e.code}: {body}")
            input("  Загрузи модель в LM Studio и нажми Enter (или Ctrl+C для выхода)... ")
            text, toks = chat(base, model, system, user, args.temperature, args.max_tokens, args.timeout)
        res["gen_s"] += time.time() - t
        res["tokens"] += toks
        (tdir / f"raw_{attempt}.txt").write_text(text, encoding="utf-8")
        new_code = extract_java(text)
        if not new_code:
            res["error"] = "в ответе нет Java-кода"
            user = task_prompt(task) + "\n\nYour last answer contained no ```java block. Answer with the code block only."
            continue
        code = new_code
        (tdir / f"attempt_{attempt}.java").write_text(code, encoding="utf-8")
        res["structure"] = structure_ok(code, task["cls"])
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(code, encoding="utf-8")
        print(f"  [{task['id']}] компиляция...", flush=True)
        ok, out, bs = compile_sandbox(gradle, env)
        res["build_s"] += bs
        if ok:
            res["passed"] = True
            res["first_try"] = attempt == 1
            res["error"] = ""
            print(f"  [{task['id']}] OK за {attempt} поп.")
            break
        errors = parse_errors(out)
        (tdir / f"attempt_{attempt}_errors.txt").write_text(errors, encoding="utf-8")
        res["error"] = errors.splitlines()[0] if errors else "ошибка сборки"
        print(f"  [{task['id']}] ошибки компиляции: {res['error'][:120]}")
        user = repair_prompt(task, code, errors)
    res["_code"] = code or ""
    if target.exists():
        target.unlink()   # песочница чистая для следующей задачи
    return res


def review_stage(args, base, rmodel, system, task, code, gradle, env, tdir, target):
    """Возвращает (итоговый_код, статус, заметки, секунд_генерации, секунд_сборки, токенов).
    Статусы: ok / bugs_fixed / fix_rejected / bugs_fix_failed / bugs_no_fix / error."""
    print(f"  [{task['id']}] ревью (сверка с ТЗ)...", flush=True)
    t0 = time.time()
    build_s = 0.0
    tokens = 0
    try:
        text, toks = chat(base, rmodel, system, review_prompt(task, code), args.temperature, args.max_tokens, args.timeout)
    except Exception as e:
        return code, "error", f"ревью не удалось: {e}", 0.0, 0.0, 0
    tokens += toks
    (tdir / "review_raw.txt").write_text(text, encoding="utf-8")
    clean = re.sub(r"<think>.*?</think>", "", text, flags=re.S)
    notes = re.sub(r"```.*?```", "", clean, flags=re.S).strip()
    m = re.search(r"VERDICT:\s*(OK|BUGS)", clean, flags=re.I)
    if not m or m.group(1).upper() == "OK":
        return code, "ok", notes, time.time() - t0, build_s, tokens
    new_code = extract_java(clean)
    if not new_code or new_code.strip() == code.strip():
        return code, "bugs_no_fix", notes, time.time() - t0, build_s, tokens
    (tdir / "review_fixed.java").write_text(new_code, encoding="utf-8")
    target.write_text(new_code, encoding="utf-8")
    ok, out, bs = compile_sandbox(gradle, env)
    build_s += bs
    if not ok:
        (tdir / "review_fixed_errors.txt").write_text(parse_errors(out), encoding="utf-8")
        return code, "bugs_fix_failed", notes, time.time() - t0 - build_s, build_s, tokens
    if args.no_guard:
        return new_code, "bugs_fixed", notes, time.time() - t0 - build_s, build_s, tokens
    print(f"  [{task['id']}] защита от регрессий (какая версия лучше)...", flush=True)
    try:
        gtext, gtoks = chat(base, rmodel, system, guard_prompt(task, code, new_code), args.temperature, args.max_tokens, args.timeout)
    except Exception as e:
        return code, "fix_rejected", notes + f"\n[guard не удался: {e}]", time.time() - t0 - build_s, build_s, tokens
    tokens += gtoks
    (tdir / "guard_raw.txt").write_text(gtext, encoding="utf-8")
    gclean = re.sub(r"<think>.*?</think>", "", gtext, flags=re.S)
    gm = re.search(r"VERDICT:\s*(FIXED|ORIGINAL|SAME)", gclean, flags=re.I)
    verdict = gm.group(1).upper() if gm else "ORIGINAL"
    notes += f"\n\n[guard: {verdict}]\n" + re.sub(r"```.*?```", "", gclean, flags=re.S).strip()[:1500]
    if verdict == "FIXED":
        return new_code, "bugs_fixed", notes, time.time() - t0 - build_s, build_s, tokens
    return code, "fix_rejected", notes, time.time() - t0 - build_s, build_s, tokens


def fmt_s(s):
    return f"{int(s // 60)}м{int(s % 60):02d}с"


def write_report(model, results, total_s, args):
    n = len(results)
    first = sum(1 for r in results if r["first_try"])
    done = sum(1 for r in results if r["passed"])
    lines = [f"\n## Модель: `{model}`  ({datetime.datetime.now():%Y-%m-%d %H:%M})\n",
             f"- С первой попытки: **{first}/{n}**, в итоге (до {args.attempts} попыток): **{done}/{n}**",
             f"- Общее время: {fmt_s(total_s)}, температура {args.temperature}\n",
             "| Задача | Итог | Попыток | Генерация | Сборка | Токенов | ток/с | Структура | Ревью | Ошибка |",
             "|---|---|---|---|---|---|---|---|---|---|"]
    for r in results:
        tps = r["tokens"] / r["gen_s"] if r["gen_s"] > 0 else 0
        lines.append("| {} {} | {} | {} | {} | {} | {} | {:.1f} | {} | {} | {} |".format(
            r["id"], r["name"], "✅" if r["passed"] else "❌", r["attempts"], fmt_s(r["gen_s"]),
            fmt_s(r["build_s"]), r["tokens"], tps, "да" if r["structure"] else "нет", r["review"],
            (r["error"] or "").replace("|", "/")[:90]))
    text = "\n".join(lines) + "\n"
    with open(REPORT, "a", encoding="utf-8") as f:
        f.write(text)
    print(text)


def write_digest(model, results, total_s, args):
    """Один файл со всем нужным для проверки лидом: итоги, заметки ревью, финальный код."""
    out = [f"# Digest: `{model}` ({datetime.datetime.now():%Y-%m-%d %H:%M}), всего {fmt_s(total_s)}, "
           f"температура {args.temperature}, ревью: {'да' if args.review else 'нет'}\n"]
    for r in results:
        out.append(f"\n## {r['id']} {r['name']}: {'OK' if r['passed'] else 'НЕ СОБРАЛОСЬ'}, попыток {r['attempts']}, "
                   f"ревью: {r['review']}\n")
        if r["error"]:
            out.append(f"Последняя ошибка: `{r['error'][:200]}`\n")
        if r["review_notes"]:
            out.append("Заметки ревью модели:\n```\n" + r["review_notes"][:2500] + "\n```\n")
        if r["_code"]:
            out.append("Финальный код:\n```java\n" + r["_code"] + "```\n")
    with open(ROOT / "bench_digest.md", "a", encoding="utf-8") as f:
        f.write("\n".join(out) + "\n")


def main():
    ap = argparse.ArgumentParser(description="Бенчмарк локальной модели на задачах мода Bedlam")
    ap.add_argument("--base-url", default="http://localhost:1234/v1")
    ap.add_argument("--model", action="append", help="id модели (можно несколько раз)")
    ap.add_argument("--list", action="store_true", help="показать модели LM Studio и выйти")
    ap.add_argument("--tasks", default="", help="например T1,T3 (по умолчанию все)")
    ap.add_argument("--attempts", type=int, default=4, help="попыток на задачу (1 генерация + исправления)")
    ap.add_argument("--temperature", type=float, default=0.2)
    ap.add_argument("--max-tokens", type=int, default=6000)
    ap.add_argument("--timeout", type=int, default=3600, help="секунд ожидания одного ответа модели")
    ap.add_argument("--review", action="store_true", help="после успешной сборки: ревью кода против ТЗ + правка багов")
    ap.add_argument("--reviewer", default=None, help="id другой модели для ревью (по умолчанию та же); ревью идёт ПОСЛЕ всех задач, модель меняется один раз")
    ap.add_argument("--no-guard", action="store_true", help="не проверять 'исправления' ревью на регрессии")
    ap.add_argument("--skip-baseline", action="store_true", help="не проверять, что проект собирается")
    args = ap.parse_args()
    base = args.base_url.rstrip("/")

    try:
        models = list_models(base)
    except Exception as e:
        sys.exit(f"Не удалось связаться с LM Studio ({base}): {e}\n"
                 "Открой LM Studio -> вкладка Developer -> Start Server.")
    if args.list:
        print("Модели, которые видит LM Studio:")
        for m in models:
            print("  ", m)
        return
    chosen = args.model or models[:1]
    if not chosen:
        sys.exit("В LM Studio не загружена ни одна модель.")

    for need in ("build.gradle", "src"):
        if not (ROOT / need).exists():
            sys.exit(f"Положи model_bench.py в корень проекта (не найдено {need}).")
    gradle, env = find_env()
    if not gradle:
        sys.exit("Не найден Gradle. Сначала запусти python setup_and_build.py (он скачает JDK и Gradle).")

    wanted = {t.strip().upper() for t in args.tasks.split(",") if t.strip()}
    tasks = [t for t in TASKS if not wanted or t["id"] in wanted]

    print("Готовлю песочницу и проверяю, что проект собирается (первый раз долго)...")
    sync_sandbox()
    if not args.skip_baseline:
        ok, out, s = compile_sandbox(gradle, env)
        if not ok:
            print(parse_errors(out))
            sys.exit("Проект сам по себе не собирается — сначала почини сборку (python setup_and_build.py).")
        print(f"База собирается ({fmt_s(s)}).")

    system = build_system_prompt()
    for model in chosen:
        print(f"\n=== Модель: {model} ===")
        run_dir = RUNS / safe_name(model) / datetime.datetime.now().strftime("%Y%m%d_%H%M%S")
        results = []
        t0 = time.time()
        try:
            for task in tasks:
                print(f"\n{task['id']} — {task['name']}")
                results.append(run_task(args, base, model, system, task, gradle, env, run_dir))
            if args.review:
                rmodel = args.reviewer or model
                if rmodel != model:
                    print(f"\n=== Фаза ревью, модель-ревьюер: {rmodel} ===\n(если в LM Studio включена загрузка по требованию, модель сменится сама; иначе загрузи её вручную)")
                    try:
                        input("Нажми Enter, когда модель-ревьюер готова... ")
                    except EOFError:
                        pass
                for r, task in zip(results, tasks):
                    if not r["passed"]:
                        continue
                    tdir = run_dir / task["id"]
                    target = WORK / EVENT_DIR / (task["cls"] + ".java")
                    code, status, notes, gs, bs, toks = review_stage(args, base, rmodel, system, task, r["_code"],
                                                                      gradle, env, tdir, target)
                    if target.exists():
                        target.unlink()
                    r["_code"] = code
                    r["review"] = status
                    r["review_notes"] = notes
                    r["gen_s"] += gs
                    r["build_s"] += bs
                    r["tokens"] += toks
                    print(f"  [{task['id']}] ревью: {status}")
        except KeyboardInterrupt:
            print("\nПрервано — сохраняю то, что успело выполниться.")
        run_dir.mkdir(parents=True, exist_ok=True)
        total_s = time.time() - t0
        write_digest(model, results, total_s, args)
        for r in results:
            r.pop("_code", None)
        (run_dir / "summary.json").write_text(json.dumps(results, ensure_ascii=False, indent=2), encoding="utf-8")
        write_report(model, results, total_s, args)
    print(f"Отчёт: {REPORT}\nПришли мне ОДИН файл: {ROOT / 'bench_digest.md'}\nСырые ответы и код: {RUNS}")


if __name__ == "__main__":
    main()
