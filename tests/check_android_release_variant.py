"""Check Gradle-generated build settings without enabling a session or sending an order."""
from pathlib import Path
import re
import sys

variant, = sys.argv[1:]
assert variant in {"public", "device"}
eligible = variant == "device"
working = Path("app/build/generated")
configs = [f for f in working.rglob("BuildConfig.java") if "release" in f.parts
           and re.search(r"^package com\.example;$", f.read_text(), re.M)]
assert len(configs) == 1, f"Expected one generated release BuildConfig, got {configs}"
text = configs[0].read_text()

def read_constant(name):
    match = re.search(rf"\b{name}\s*=\s*([^;]+);", text)
    assert match, f"Missing {name} from {configs[0]}"
    return match.group(1).strip()

assert read_constant("DEBUG") == "false", "Release is unexpectedly debuggable"
assert read_constant("PARALLEL_DEVICE_SESSION") == str(eligible).lower()
base = "com.aistudio.lgdigital.kxrmqp"
assert read_constant("APPLICATION_ID").strip('"') == base + (".autopilot" if eligible else "")
assert read_constant("VERSION_CODE") == "49"
print(f"{variant} release: verified package, debug flag, trading gate setting, version code 49")
