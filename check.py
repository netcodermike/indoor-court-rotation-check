from pathlib import Path
import json
import os
import shutil
import subprocess
import sys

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

def run(fixture):
    return subprocess.run([*command(), fixture, *schema["arguments"]], cwd=root, capture_output=True,
                          text=True, encoding="utf-8", timeout=45)

if __name__ == "__main__":
    prepare()
    sample = run(schema["sample"])
    assert sample.returncode == 0, sample.stderr
    assert sample.stdout == schema['expected'], sample.stdout
    invalid = run(schema["invalid"])
    assert invalid.returncode == 2 and invalid.stderr, invalid.stdout
    print("Sample and invalid input checks passed.")
