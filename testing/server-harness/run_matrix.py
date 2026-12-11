#!/usr/bin/env python3
"""Real-server test matrix for NovaRelics.

Starts a throwaway Paper or Spigot server per version, loads NovaRelics plus the test-only
NovaRelicsTestHarness plugin, optionally connects the headless bot, and records the results in
docs/audit/test-results/real-server/<platform>-<version>/.

Every server lives in testing/server-harness/work/ and is deleted before the next run. The
Minecraft EULA is accepted only for these disposable servers; the project owner approved that on
2026-11-28. Never point this script at a real server directory.

Usage:
  python testing/server-harness/run_matrix.py --platform paper --versions 1.21.11,26.3
  python testing/server-harness/run_matrix.py --platform paper --versions all
  python testing/server-harness/run_matrix.py --platform spigot --versions 1.21.11

JDKs are taken from NR_JAVA17 / NR_JAVA21 / NR_JAVA25 (a JDK home), then JAVA_HOME_<n>_X64
(GitHub Actions), then `java` on PATH if its major version matches.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import shutil
import socket
import subprocess
import sys
import threading
import time
import urllib.request
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
CACHE = HERE / ".cache"
WORK = HERE / "work"
RESULTS = ROOT / "docs" / "audit" / "test-results" / "real-server"
UA = "NovaRelics-test-harness/1.0 (+https://github.com/)"
FILL = "https://fill.papermc.io/v3/projects/paper"
BUILDTOOLS = "https://hub.spigotmc.org/jenkins/job/BuildTools/lastSuccessfulBuild/artifact/target/BuildTools.jar"

# Declared support range (plugin README): 1.20 through 26.4, release versions only.
PAPER_RANGE = re.compile(r"^(1\.20(\.\d+)?|1\.21(\.\d+)?|26\.\d+(\.\d+)?)$")

LINKAGE = re.compile(r"(ClassNotFoundException|NoClassDefFoundError|NoSuchMethodError|NoSuchFieldError|"
                     r"IncompatibleClassChangeError|UnsupportedClassVersionError|AbstractMethodError)")


def rm_tree(path: Path) -> None:
    """rmtree that also removes read-only files (git objects on Windows), then checks it worked."""
    import stat

    def unlock(func, p, _exc):
        os.chmod(p, stat.S_IWRITE)
        func(p)

    if path.exists():
        if sys.version_info >= (3, 12):
            shutil.rmtree(path, onexc=unlock)
        else:
            shutil.rmtree(path, onerror=unlock)
    if path.exists():
        raise RuntimeError(f"could not delete {path}")


def scrub(text: str) -> str:
    """Replaces this checkout's absolute path (all spellings) with <repo>, so results can be committed."""
    import urllib.parse
    root = str(ROOT)
    forms = {root, root.replace("\\", "/"), root.replace("\\", "\\\\"),
             urllib.parse.quote(root.replace("\\", "/"), safe="/:")}
    for f in sorted(forms, key=len, reverse=True):
        text = text.replace(f, "<repo>")
    return text


def scrub_dir(d: Path) -> None:
    for f in d.iterdir():
        if f.is_file() and f.suffix in (".json", ".log"):
            f.write_text(scrub(f.read_text(encoding="utf-8", errors="replace")), encoding="utf-8")


def http_json(url: str):
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.load(r)


def download(url: str, dest: Path, sha256: str | None = None) -> None:
    dest.parent.mkdir(parents=True, exist_ok=True)
    tmp = dest.with_suffix(dest.suffix + ".part")
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    h = hashlib.sha256()
    with urllib.request.urlopen(req, timeout=300) as r, open(tmp, "wb") as f:
        while chunk := r.read(1 << 20):
            h.update(chunk)
            f.write(chunk)
    if sha256 and h.hexdigest() != sha256:
        tmp.unlink()
        raise RuntimeError(f"SHA-256 mismatch for {url}: got {h.hexdigest()}, expected {sha256}")
    tmp.replace(dest)


def paper_versions() -> list[str]:
    groups = http_json(FILL)["versions"]
    out = [v for vs in groups.values() for v in vs if PAPER_RANGE.match(v)]
    key = lambda v: [int(x) for x in v.split(".")]
    return sorted(out, key=key)


def paper_jar(version: str) -> tuple[Path, int]:
    meta = http_json(f"{FILL}/versions/{version}")
    java = int(meta["version"]["java"]["version"]["minimum"])
    build = http_json(f"{FILL}/versions/{version}/builds/latest")
    dl = build["downloads"]["server:default"]
    dest = CACHE / "paper" / dl["name"]
    if not dest.is_file():
        print(f"  downloading {dl['name']} ({dl['size'] / 1e6:.1f} MB), SHA-256 {dl['checksums']['sha256'][:12]}…")
        download(dl["url"], dest, dl["checksums"]["sha256"])
    else:
        h = hashlib.sha256(dest.read_bytes()).hexdigest()
        if h != dl["checksums"]["sha256"]:
            dest.unlink()
            return paper_jar(version)
    return dest, java


def spigot_java(version: str) -> int:
    parts = [int(x) for x in version.split(".")]
    if parts[0] >= 26:
        return 25
    if parts[:2] == [1, 20] and (len(parts) < 3 or parts[2] < 5):
        return 17
    return 21


def spigot_jar(version: str, java_exe: str) -> tuple[Path, int]:
    java = spigot_java(version)
    dest = CACHE / "spigot" / f"spigot-{version}.jar"
    if dest.is_file():
        return dest, java
    bt = CACHE / "buildtools" / "BuildTools.jar"
    if not bt.is_file():
        print("  downloading BuildTools.jar from hub.spigotmc.org")
        download(BUILDTOOLS, bt)
    # BuildTools' git patching breaks under long Windows paths and CRLF conversion, so it works in a
    # short directory without spaces (set NR_BUILDTOOLS_DIR on Windows), with long paths and no autocrlf.
    base = Path(os.environ.get("NR_BUILDTOOLS_DIR") or CACHE / "buildtools")
    work = base / f"w{version.replace('.', '')}"
    rm_tree(work)
    work.mkdir(parents=True, exist_ok=True)
    env = dict(os.environ, GIT_CONFIG_COUNT="2", GIT_CONFIG_KEY_0="core.longpaths", GIT_CONFIG_VALUE_0="true",
               GIT_CONFIG_KEY_1="core.autocrlf", GIT_CONFIG_VALUE_1="false")
    print(f"  building Spigot {version} with BuildTools (several minutes)…")
    log = CACHE / "buildtools" / f"buildtools-{version}.log"
    with open(log, "w", encoding="utf-8") as lf:
        rc = subprocess.call([java_exe, "-jar", str(bt), "--rev", version, "--output-dir", str(dest.parent),
                              "--disable-java-check"], cwd=work, env=env, stdout=lf, stderr=subprocess.STDOUT)
    if rc == 0 and dest.is_file():
        rm_tree(work)
    if rc != 0 or not dest.is_file():
        raise RuntimeError(f"BuildTools failed for {version} (exit {rc}); see {log}")
    return dest, java


def java_major(exe: str) -> int | None:
    try:
        out = subprocess.run([exe, "-version"], capture_output=True, text=True, timeout=30).stderr
    except OSError:
        return None
    m = re.search(r'version "(\d+)', out)
    return int(m.group(1)) if m else None


def find_java(major: int) -> str:
    exe = "java.exe" if os.name == "nt" else "java"
    for var in (f"NR_JAVA{major}", f"JAVA_HOME_{major}_X64", f"JAVA_HOME_{major}_AARCH64"):
        home = os.environ.get(var)
        if home and (Path(home) / "bin" / exe).is_file():
            return str(Path(home) / "bin" / exe)
    if java_major("java") == major:
        return "java"
    raise RuntimeError(f"no JDK {major} found; set NR_JAVA{major} to a JDK {major} home")


def free_port() -> int:
    with socket.socket() as s:
        s.bind(("127.0.0.1", 0))
        return s.getsockname()[1]


def bot_supports(version: str) -> bool:
    bot = HERE / "bot"
    if not (bot / "node_modules" / "mineflayer").is_dir() or shutil.which("node") is None:
        return False
    # mineflayer drives any version minecraft-data has protocol data for
    script = "process.exit(require('minecraft-data')(process.argv[1]) ? 0 : 1)"
    return subprocess.call(["node", "-e", script, version], cwd=bot) == 0


def plugin_jar() -> Path:
    jars = [p for p in (ROOT / "target").glob("NovaRelics-*.jar")
            if not p.name.startswith("original-") and not p.name.endswith("-shaded.jar")]
    if not jars:
        raise RuntimeError("build the plugin first: mvn -B package -DskipTests")
    return max(jars, key=lambda p: p.stat().st_mtime)


def harness_jar() -> Path:
    jar = HERE / "plugin" / "target" / "NovaRelicsTestHarness.jar"
    if not jar.is_file():
        raise RuntimeError("build the harness first: mvn -B -f testing/server-harness/plugin/pom.xml package")
    return jar


def write_server_files(srv: Path, port: int) -> None:
    (srv / "plugins").mkdir(parents=True)
    (srv / "eula.txt").write_text(
        "# Disposable NovaRelics test server. EULA accepted by the project owner for test servers\n"
        "# (https://aka.ms/MinecraftEULA), approval given 2026-11-28.\n"
        "eula=true\n", encoding="utf-8")
    props = {
        "online-mode": "false", "enforce-secure-profile": "false", "server-ip": "127.0.0.1",
        "server-port": str(port), "level-type": "minecraft\\:flat", "generate-structures": "false",
        "spawn-protection": "0", "view-distance": "3", "simulation-distance": "3", "max-players": "2",
        "difficulty": "peaceful", "spawn-monsters": "false", "spawn-animals": "false", "spawn-npcs": "false",
        "motd": "NovaRelics test server", "enable-query": "false", "enable-rcon": "false",
        "sync-chunk-writes": "false", "allow-flight": "true",
    }
    (srv / "server.properties").write_text("".join(f"{k}={v}\n" for k, v in props.items()), encoding="utf-8")


def scan_log(text: str) -> list[str]:
    problems = []
    lines = text.splitlines()
    for i, line in enumerate(lines):
        if LINKAGE.search(line):
            problems.append(line.strip())
        elif re.search(r"\[NovaRelics\]|NovaRelics v\d|novarelics", line) and \
                re.search(r"\b(WARN|WARNING|ERROR|SEVERE)\b|Exception|Error", line):
            problems.append(line.strip())
        elif re.search(r"\bat dev\.aponder\.novarelics\.(?!harness)", line):
            problems.append(f"stack frame: {line.strip()} (after: {lines[max(0, i - 1)].strip()[:160]})")
    seen, out = set(), []
    for p in problems:
        if p not in seen:
            seen.add(p)
            out.append(p)
    return out[:40]


def run_one(platform: str, version: str, timeout: int) -> dict:
    label = f"{platform}-{version}"
    out_dir = RESULTS / label
    shutil.rmtree(out_dir, ignore_errors=True)
    out_dir.mkdir(parents=True)
    print(f"== {label}")
    try:
        if platform == "paper":
            jar, java = paper_jar(version)
        else:
            jar, java = spigot_jar(version, find_java(spigot_java(version)))
        java_exe = find_java(java)
    except Exception as e:  # noqa: BLE001 - recorded as a setup failure
        summary = {"target": label, "status": "SETUP-FAILED", "detail": str(e)}
        (out_dir / "summary.json").write_text(json.dumps(summary, indent=2), encoding="utf-8")
        print(f"  setup failed: {e}")
        return summary

    srv = WORK / label
    shutil.rmtree(srv, ignore_errors=True)
    port = free_port()
    write_server_files(srv, port)
    shutil.copy2(plugin_jar(), srv / "plugins" / "NovaRelics.jar")
    shutil.copy2(harness_jar(), srv / "plugins" / "NovaRelicsTestHarness.jar")
    use_bot = bot_supports(version)

    cmd = [java_exe, "-Xms512M", "-Xmx1536M", f"-Dnrharness.bot={str(use_bot).lower()}",
           "-Dpaper.disableChannelLimit=true", "-DPaper.IgnoreJavaVersion=true",
           # no JLine: on Windows its native isatty() blocks shutdown of a server whose stdin is a pipe
           "-Dterminal.jline=false", "-Dterminal.ansi=false",
           "-jar", str(jar), "--nogui"]
    print(f"  {jar.name} on Java {java_major(java_exe)}, port {port}, bot={'yes' if use_bot else 'no'}")
    started = time.time()
    console = open(out_dir / "console.log", "w", encoding="utf-8", errors="replace")
    proc = subprocess.Popen(cmd, cwd=srv, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                            text=True, encoding="utf-8", errors="replace")
    done = threading.Event()
    bot_proc: list[subprocess.Popen] = []
    startup_seconds: list[float] = []

    def pump():
        for line in proc.stdout:
            console.write(line)
            console.flush()
            if not done.is_set() and re.search(r"Done \(\d", line):
                done.set()
                startup_seconds.append(round(time.time() - started, 1))
                if use_bot:
                    bot_log = open(out_dir / "bot.log", "w", encoding="utf-8")
                    bot_proc.append(subprocess.Popen(["node", "bot.js", str(port), version], cwd=HERE / "bot",
                                                     stdout=bot_log, stderr=subprocess.STDOUT))
        console.flush()

    t = threading.Thread(target=pump, daemon=True)
    t.start()
    timed_out = False
    try:
        proc.wait(timeout=timeout)
    except subprocess.TimeoutExpired:
        timed_out = True
        try:
            proc.stdin.write("stop\n")
            proc.stdin.flush()
            proc.wait(timeout=60)
        except Exception:  # noqa: BLE001
            proc.kill()
    t.join(timeout=10)
    console.close()
    for b in bot_proc:
        try:
            b.wait(timeout=10)
        except subprocess.TimeoutExpired:
            b.kill()

    latest = srv / "logs" / "latest.log"
    log_text = latest.read_text(encoding="utf-8", errors="replace") if latest.is_file() else ""
    if log_text:
        (out_dir / "latest.log").write_text(log_text, encoding="utf-8")
    res_file = srv / "plugins" / "NovaRelicsTestHarness" / "results.json"
    scenarios = []
    server = ""
    if res_file.is_file():
        data = json.loads(res_file.read_text(encoding="utf-8"))
        scenarios = data["scenarios"]
        server = data.get("server", "")
    problems = scan_log(log_text)
    scenarios.append({"name": "log free of linkage errors and NovaRelics exceptions",
                      "status": "PASS" if log_text and not problems else "FAIL",
                      "detail": "; ".join(problems) if problems else ("no log" if not log_text else "clean")})
    disabled = "Disabling NovaRelics" in log_text
    scenarios.append({"name": "clean shutdown", "status": "PASS" if disabled and not timed_out and proc.returncode == 0 else "FAIL",
                      "detail": f"exit={proc.returncode}, timed_out={timed_out}, NovaRelics disabled={disabled}"})
    if not res_file.is_file():
        scenarios.insert(0, {"name": "harness results", "status": "FAIL", "detail": "harness wrote no results"})

    failed = [s for s in scenarios if s["status"] == "FAIL"]
    summary = {
        "target": label, "server": server, "java": java_major(java_exe), "serverJar": jar.name,
        "startupSeconds": startup_seconds[0] if startup_seconds else None,
        "wallSeconds": round(time.time() - started, 1), "bot": use_bot,
        "status": "FAIL" if failed else "PASS", "scenarios": scenarios,
    }
    (out_dir / "summary.json").write_text(json.dumps(summary, indent=2), encoding="utf-8")
    scrub_dir(out_dir)
    for s in scenarios:
        print(f"  {s['status']:7} {s['name']}" + (f" - {s['detail']}" if s["status"] != "PASS" else ""))
    shutil.rmtree(srv, ignore_errors=True)
    return summary


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--platform", choices=["paper", "spigot"], default="paper")
    ap.add_argument("--versions", default="1.21.11", help="comma-separated, or 'all' (Paper only)")
    ap.add_argument("--timeout", type=int, default=420, help="seconds per server")
    args = ap.parse_args()

    versions = paper_versions() if args.versions == "all" else [v.strip() for v in args.versions.split(",") if v.strip()]
    if args.versions == "all" and args.platform != "paper":
        print("'all' is only supported for Paper", file=sys.stderr)
        return 2
    summaries = [run_one(args.platform, v, args.timeout) for v in versions]

    index = RESULTS / f"matrix-{args.platform}.json"
    prev = json.loads(index.read_text(encoding="utf-8")) if index.is_file() else {}
    for s in summaries:
        prev[s["target"]] = {k: s.get(k) for k in ("status", "server", "java", "serverJar", "startupSeconds", "bot")}
        prev[s["target"]]["failed"] = [x["name"] for x in s.get("scenarios", []) if x["status"] == "FAIL"]
        prev[s["target"]]["skipped"] = [x["name"] for x in s.get("scenarios", []) if x["status"] == "SKIPPED"]
    index.write_text(json.dumps(dict(sorted(prev.items())), indent=2), encoding="utf-8")
    bad = [s["target"] for s in summaries if s["status"] != "PASS"]
    print(f"\n{len(summaries) - len(bad)}/{len(summaries)} passed" + (f"; failing: {', '.join(bad)}" if bad else ""))
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
