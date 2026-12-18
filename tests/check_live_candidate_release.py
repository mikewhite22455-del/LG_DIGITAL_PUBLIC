"""Verify candidate build identity and signed outputs without opening a trading session."""

import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import xml.etree.ElementTree as ET


PACKAGE = "com.aistudio.lgdigital.kxrmqp"
VERSION_NAME = "2.5.25"
VERSION_CODE = "52"


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def command(*args):
    result = subprocess.run(args, capture_output=True, text=True, check=False)
    require(result.returncode == 0, f"Verification command failed: {Path(args[0]).name}")
    return result.stdout


def verify_build_config(root):
    configs = [
        path for path in (root / "app/build/generated").rglob("BuildConfig.java")
        if "release" in path.parts
        and re.search(r"^package com\.example;$", path.read_text(), re.M)
    ]
    require(len(configs) == 1, "Expected exactly one generated release BuildConfig")
    source = configs[0].read_text()
    expected = {
        "DEBUG": "false",
        "PARALLEL_DEVICE_SESSION": "false",
        "PLAY_LIVE_SPOT_CANDIDATE": "true",
        "APPLICATION_ID": json.dumps(PACKAGE),
        "VERSION_CODE": VERSION_CODE,
        "VERSION_NAME": json.dumps(VERSION_NAME),
    }
    for name, value in expected.items():
        matches = re.findall(rf"\b{name}\s*=\s*([^;]+);", source)
        require(len(matches) == 1 and matches[0].strip() == value,
                f"Live candidate BuildConfig mismatch: {name}")
    return expected


def test_evidence(root, task):
    reports = sorted((root / "app/build/test-results" / task).glob("TEST-*.xml"))
    require(bool(reports), f"Missing {task} reports")
    totals = {key: 0 for key in ("tests", "failures", "errors", "skipped")}
    eligibility_passed = False
    for report in reports:
        suite = ET.parse(report).getroot()
        for key in totals:
            totals[key] += int(suite.get(key, "0"))
        for case in suite.iter("testcase"):
            if (case.get("classname", "").endswith(".LiveBuildEligibilityTest")
                    and case.find("failure") is None and case.find("error") is None
                    and case.find("skipped") is None):
                eligibility_passed = True
    require(totals["tests"] > 0 and totals["failures"] == 0 and totals["errors"] == 0,
            f"{task} did not pass")
    require(eligibility_passed, f"{task} did not exercise the build eligibility gate")
    return totals


def sha256(path):
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def verify_apk(apk, aapt, apksigner, expected_signer):
    badging = command(aapt, "dump", "badging", str(apk))
    package_line = next((line for line in badging.splitlines() if line.startswith("package:")), "")
    fields = dict(re.findall(r"(\w+)='([^']*)'", package_line))
    require(fields.get("name") == PACKAGE and fields.get("versionCode") == VERSION_CODE
            and fields.get("versionName") == VERSION_NAME,
            "Signed APK package or version differs from live candidate 52")
    require("application-debuggable" not in badging, "Signed APK must not be debuggable")
    certificate = command(apksigner, "verify", "--verbose", "--print-certs", str(apk))
    signers = re.findall(r"Signer #\d+ certificate SHA-256 digest:\s*([0-9a-fA-F]{64})", certificate)
    require([signer.lower() for signer in signers] == [expected_signer],
            "Signed APK does not have exactly the validated production signer")
    return {"name": PACKAGE, "version_code": int(VERSION_CODE), "version_name": VERSION_NAME}


def verify_aab_signer(aab, expected_signer):
    # jarsigner verifies the archive in the signing step. Read its public signing
    # certificate here to ensure the AAB and APK use the same validated key.
    output = command("keytool", "-printcert", "-rfc", "-jarfile", str(aab))
    certificates = re.findall(r"-----BEGIN CERTIFICATE-----\s*(.*?)\s*-----END CERTIFICATE-----",
                              output, re.S)
    require(bool(certificates), "Signed AAB has no readable signing certificate")
    first = base64.b64decode("".join(certificates[0].split()), validate=True)
    require(hashlib.sha256(first).hexdigest() == expected_signer,
            "Signed AAB does not use the validated production signer")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--build-config-only", action="store_true")
    parser.add_argument("--apk", type=Path)
    parser.add_argument("--aab", type=Path)
    parser.add_argument("--aapt")
    parser.add_argument("--apksigner")
    parser.add_argument("--expected-signing-sha256")
    parser.add_argument("--report", type=Path)
    args = parser.parse_args()
    root = Path.cwd()
    build_config = verify_build_config(root)
    if args.build_config_only:
        print("Live candidate 52: generated release package, version and build gates verified.")
        return

    require(all((args.apk, args.aab, args.aapt, args.apksigner,
                 args.expected_signing_sha256, args.report)),
            "Full verification requires APK, AAB, SDK tools, validated signer and report path")
    expected_signer = args.expected_signing_sha256.lower()
    require(re.fullmatch(r"[0-9a-f]{64}", expected_signer), "Invalid expected signing fingerprint")
    require(args.apk.is_file() and args.aab.is_file(), "Signed candidate outputs are missing")
    commit = command("git", "rev-parse", "HEAD").strip()
    if os.environ.get("GITHUB_SHA"):
        require(commit == os.environ["GITHUB_SHA"], "Checkout differs from requested source commit")
    package = verify_apk(args.apk, args.aapt, args.apksigner, expected_signer)
    verify_aab_signer(args.aab, expected_signer)
    report = {
        "status": "signed_candidate_verified",
        "source_commit": commit,
        "package": package,
        "build_config": build_config,
        "signer_sha256": expected_signer,
        "tests": {task: test_evidence(root, task)
                  for task in ("testDebugUnitTest", "testReleaseUnitTest")},
        "artifacts": [{"filename": path.name, "size_bytes": path.stat().st_size,
                       "sha256": sha256(path)} for path in (args.apk, args.aab)],
        "scope": "Build evidence only; no device, live exchange, regional eligibility or public-release approval.",
    }
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print("Live candidate 52: package, version, build gates, signatures and offline test evidence verified.")


if __name__ == "__main__":
    main()
