"""Check Gradle-generated Phase B 2.5.25 (52) release build settings without sending any order."""
from pathlib import Path
import re
import sys

variant, = sys.argv[1:]
assert variant in {"public", "device"}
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
assert read_constant("PARALLEL_DEVICE_SESSION") == "true", "Phase B release must enable PARALLEL_DEVICE_SESSION"
base = "com.aistudio.lgdigital.kxrmqp"
assert read_constant("APPLICATION_ID").strip('"') == base + (".autopilot" if variant == "device" else "")
assert read_constant("VERSION_CODE") == "52", f"Expected VERSION_CODE 52, got {read_constant('VERSION_CODE')}"
assert read_constant("VERSION_NAME").strip('"').startswith("2.5.25")
print(f"{variant} Phase B release: verified package, non-debug, PARALLEL_DEVICE_SESSION=true, version 2.5.25 (52)")
