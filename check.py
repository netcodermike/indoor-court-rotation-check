from pathlib import Path
import json
import os
import shutil
import subprocess
import sys
from tempfile import TemporaryDirectory

root = Path(__file__).resolve().parent
schema = json.loads((root / "check.json").read_text(encoding="utf-8"))

def java(binary):
    home = os.environ.get("SURFINGCODER_JAVA_HOME") or os.environ.get("JAVA_HOME")
    if not home:
        return binary
    name = binary + (".exe" if os.name == "nt" else "")
    return str(Path(home) / "bin" / name)

def prepare():
    if "{java}" in schema["command"]:
        (root / "bin").mkdir(exist_ok=True)
        subprocess.run([java("javac"), "-Xlint:all", "-Werror", "-d", "bin", "Main.java"],
                       cwd=root, check=True, timeout=60)

def command():
    tools = {"{python}": sys.executable, "{bash}": "bash", "{java}": java("java")}
    if os.name == "nt" and "{bash}" in schema["command"]:
        git = shutil.which("git")
        if not git:
            raise RuntimeError("Git Bash is required on Windows.")
        tools["{bash}"] = str(Path(git).resolve().parents[1] / "bin/bash.exe")
    return [tools.get(element, element) for element in schema["command"]]

def run(fixture, *options):
    return subprocess.run([*command(), str(fixture), *schema["arguments"], *options], cwd=root, capture_output=True,
                          text=True, encoding="utf-8", timeout=45)

if __name__ == "__main__":
    prepare()
    sample = run(schema["sample"])
    assert sample.returncode == 0, sample.stderr
    assert sample.stdout == schema['expected'], sample.stdout
    invalid = run(schema["invalid"])
    assert invalid.returncode == 2 and invalid.stderr, invalid.stdout
    extended = run(schema["sample"], "--total-rounds", "8")
    assert extended.returncode == 0, extended.stderr
    assert "Rounds: 8 | Minutes per round: 12 | Conflicts: 2" in extended.stdout
    assert "Oar\t3\t36\t4" in extended.stdout and "Tide\t4\t48\t4" in extended.stdout
    short = run(schema["sample"], "--total-rounds", "3")
    assert short.returncode == 2 and "last listed round (4)" in short.stderr, short.stderr
    oversized = run(schema["sample"], "--total-rounds", "999999999999")
    assert oversized.returncode == 2 and "Total rounds" in oversized.stderr, oversized.stderr
    with TemporaryDirectory() as directory:
        spreadsheet = Path(directory) / "spreadsheet.tsv"
        spreadsheet.write_text("round\tcourt\tteam_a\tteam_b\n1\tA\tRécif\tPaddle\n", encoding="utf-8-sig")
        bom = run(spreadsheet)
        assert bom.returncode == 0 and "Récif\t1\t12\t0" in bom.stdout, bom.stderr
    print("Sample, invalid input, trailing idle rounds and UTF-8 spreadsheet checks passed.")
