#!/usr/bin/env python3
"""Sign a release APK with the externally stored, pinned Farm Helper identity.

Unsigned Gradle output is staging material. Only this verified signing path
produces a distributable release. Passwords are passed by file, never by value.
"""

import argparse
from dataclasses import dataclass
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import stat
import struct
import subprocess
import sys
import tempfile
import zipfile


ROOT = Path(__file__).resolve().parents[1]


class ReleaseError(Exception):
    """A release requirement was not met; no replacement key is generated."""


def fingerprint(value):
    result = str(value).replace(":", "").strip().lower()
    if not re.fullmatch(r"[0-9a-f]{64}", result):
        raise ReleaseError("The public signing policy needs a valid SHA-256 certificate pin.")
    return result


@dataclass(frozen=True)
class Policy:
    package: str
    alias: str
    certificate: str


def load_policy(root=ROOT):
    try:
        data = json.loads((root / "release-signing.json").read_text(encoding="utf-8"))
    except (OSError, ValueError) as error:
        raise ReleaseError("Cannot read the public release-signing.json policy.") from error
    if not isinstance(data, dict) or data.get("schemaVersion") != 1 or data.get("packageName") != "com.seaside.helper":
        raise ReleaseError("The release policy must identify com.seaside.helper with schema 1.")
    alias = data.get("keyAlias", "")
    if not isinstance(alias, str) or not re.fullmatch(r"[A-Za-z0-9_.-]{1,80}", alias):
        raise ReleaseError("The release policy needs an explicit key alias.")
    return Policy(data["packageName"], alias, fingerprint(data.get("certificateSha256", "")))


def source_version(root=ROOT):
    try:
        source = (root / "app/build.gradle").read_text(encoding="utf-8")
    except OSError as error:
        raise ReleaseError("Cannot read app/build.gradle for the expected version.") from error
    codes = re.findall(r"\bversionCode\s+(\d+)\b", source)
    names = re.findall(r"\bversionName\s+['\"]([^'\"]+)['\"]", source)
    packages = re.findall(r"\bapplicationId\s+['\"]([^'\"]+)['\"]", source)
    if len(codes) != 1 or len(names) != 1 or packages != ["com.seaside.helper"]:
        raise ReleaseError("Expected one explicit app package, versionCode and versionName.")
    return int(codes[0]), names[0]


def private_file(name, environment, root=ROOT, password=False):
    value = environment.get(name, "")
    if not value:
        raise ReleaseError(name + " must point to an external private file.")
    try:
        path = Path(value).expanduser().resolve(strict=True)
        info = path.stat()
    except (OSError, RuntimeError) as error:
        raise ReleaseError(name + " does not resolve to a readable private file.") from error
    if path == root.resolve() or root.resolve() in path.parents:
        raise ReleaseError(name + " must be outside the repository, including symlink targets.")
    if not stat.S_ISREG(info.st_mode) or info.st_size == 0:
        raise ReleaseError(name + " must be a nonempty regular file.")
    if os.name == "posix" and info.st_mode & 0o077:
        raise ReleaseError(name + " must be private to its owner (chmod 600).")
    if password:
        if info.st_size > 4096:
            raise ReleaseError(name + " must contain one password line.")
        try:
            content = path.read_bytes()
        except OSError as error:
            raise ReleaseError(name + " is not readable.") from error
        if content.endswith(b"\r\n"):
            content = content[:-2]
        elif content.endswith(b"\n"):
            content = content[:-1]
        if not content or any(c in content for c in (b"\r", b"\n", b"\x00")):
            raise ReleaseError(name + " must contain exactly one nonempty password line.")
    return path


@dataclass(frozen=True)
class SigningFiles:
    keystore: Path
    store_password: Path
    key_password: Path


def signing_files(environment, root=ROOT):
    return SigningFiles(
        private_file("SEASIDE_KEYSTORE", environment, root),
        private_file("SEASIDE_STORE_PASSWORD_FILE", environment, root, password=True),
        private_file("SEASIDE_KEY_PASSWORD_FILE", environment, root, password=True),
    )


@dataclass(frozen=True)
class Tools:
    apksigner: Path
    zipalign: Path
    aapt: Path
    keytool: Path


def toolchain(environment):
    build_tools = environment.get("SEASIDE_BUILD_TOOLS", "")
    if not build_tools:
        sdk = environment.get("ANDROID_SDK_ROOT") or environment.get("ANDROID_HOME")
        if not sdk:
            raise ReleaseError("Set ANDROID_SDK_ROOT or ANDROID_HOME to the Android SDK.")
        build_tools = str(Path(sdk) / "build-tools/35.0.0")
    java_home = environment.get("JAVA_HOME")
    keytool = str(Path(java_home) / "bin/keytool") if java_home else shutil.which("keytool")
    if not keytool:
        raise ReleaseError("A JDK keytool is required; set JAVA_HOME.")
    paths = [Path(build_tools) / name for name in ("apksigner", "zipalign", "aapt")]
    paths.append(Path(keytool))
    if any(not p.is_file() or not os.access(p, os.X_OK) for p in paths):
        raise ReleaseError("Android build-tools 35 and JDK keytool must be executable.")
    return Tools(*paths)


def run_tool(arguments, label, allow_failure=False, cwd=None):
    """Capture tool diagnostics: even failing signing tools must not print secrets."""
    try:
        result = subprocess.run([str(a) for a in arguments], cwd=cwd,
                                stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                                stdin=subprocess.DEVNULL, check=False)
    except OSError as error:
        raise ReleaseError(label + " could not start.") from error
    if result.returncode and not allow_failure:
        raise ReleaseError(label + " failed (exit " + str(result.returncode) + ").")
    return result


def check_identity(policy, files, tools):
    certificate = run_tool([
        tools.keytool, "-exportcert", "-alias", policy.alias,
        "-keystore", files.keystore, "-storepass:file", files.store_password,
    ], "Signing certificate check").stdout
    if hashlib.sha256(certificate).hexdigest() != policy.certificate:
        raise ReleaseError("The keystore certificate differs from the committed release pin.")


def inspect_manifest(apk, policy, expected_version, tools):
    badging = run_tool([tools.aapt, "dump", "badging", apk], "APK manifest inspection").stdout.decode("utf-8", "replace")
    match = re.search(r"^package: name='([^']+)' versionCode='(\d+)' versionName='([^']*)'", badging, re.M)
    if not match or match.group(1) != policy.package:
        raise ReleaseError("APK package does not match the committed release policy.")
    if (int(match.group(2)), match.group(3)) != expected_version:
        raise ReleaseError("APK version does not match app/build.gradle; use the matching source commit.")
    if re.search(r"^application-debuggable\b", badging, re.M):
        raise ReleaseError("A debuggable APK cannot be distributed by the release signing path.")
    permissions = run_tool([tools.aapt, "dump", "permissions", apk], "APK permission inspection").stdout.decode("utf-8", "replace")
    if "android.permission.INTERNET" in permissions:
        raise ReleaseError("Release APK unexpectedly requests INTERNET permission.")


def assert_unsigned(apk, tools):
    """Reject signed or damaged signed input, instead of silently replacing its signer."""
    try:
        with zipfile.ZipFile(apk) as archive:
            if any(re.fullmatch(r"META-INF/[^/]+\.(RSA|DSA|EC|SF)", name.upper()) for name in archive.namelist()):
                raise ReleaseError("Input contains JAR signing material; use the unsigned release APK.")
        size = apk.stat().st_size
        with apk.open("rb") as stream:
            stream.seek(max(0, size - 65557))
            tail = stream.read()
            index = tail.rfind(b"PK\x05\x06")
            if index < 0 or len(tail) - index < 22:
                raise ReleaseError("Input APK has no valid ZIP end record.")
            end = struct.unpack_from("<4s4H2LH", tail, index)
            if index + 22 + end[-1] != len(tail) or end[6] == 0xffffffff:
                raise ReleaseError("Unsupported APK ZIP end record.")
            directory = end[6]
            if directory < 0 or directory >= size:
                raise ReleaseError("Invalid APK ZIP directory.")
            if directory >= 16:
                stream.seek(directory - 16)
                if stream.read(16) == b"APK Sig Block 42":
                    raise ReleaseError("Input already has an APK signing block; use unsigned release output.")
    except (OSError, zipfile.BadZipFile, struct.error) as error:
        raise ReleaseError("Input APK is not a readable ZIP archive.") from error
    result = run_tool([tools.apksigner, "verify", apk], "Unsigned APK inspection", allow_failure=True)
    if result.returncode == 0:
        raise ReleaseError("Input is already signed; use the exact unsigned release APK.")
    if result.returncode != 1:
        raise ReleaseError("Could not confirm that the input APK is unsigned.")


def verify_apk(apk, policy, expected_version, tools):
    inspect_manifest(apk, policy, expected_version, tools)
    verification = run_tool([tools.apksigner, "verify", "--verbose", "--print-certs", apk], "Release signature verification").stdout.decode("utf-8", "replace")
    signers = re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F:]+)$", verification, re.M)
    if len(signers) != 1 or fingerprint(signers[0]) != policy.certificate:
        raise ReleaseError("Signed APK certificate does not match the committed release pin.")
    if "Verified using v2 scheme (APK Signature Scheme v2): true" not in verification:
        raise ReleaseError("The release APK needs a valid v2 signature for its supported Android versions.")
    run_tool([tools.zipalign, "-c", "-P", "16", "4", apk], "Release ZIP alignment verification")
    return {"package": policy.package, "versionCode": expected_version[0],
            "versionName": expected_version[1], "certificateSha256": policy.certificate,
            "apkSha256": hashlib.sha256(apk.read_bytes()).hexdigest(),
            "sizeBytes": apk.stat().st_size, "apk": str(apk.resolve())}


def inspect_unsigned(apk, policy, expected_version, tools):
    inspect_manifest(apk, policy, expected_version, tools)
    assert_unsigned(apk, tools)
    return {"status": "Unsigned staging APK; not installable", "signed": False,
            "package": policy.package, "versionCode": expected_version[0],
            "versionName": expected_version[1],
            "apkSha256": hashlib.sha256(apk.read_bytes()).hexdigest(),
            "sizeBytes": apk.stat().st_size, "apk": str(apk.resolve())}


def signing_command(policy, files, tools, aligned, signed):
    command = [tools.apksigner, "sign", "--ks", files.keystore,
               "--ks-key-alias", policy.alias, "--ks-pass", "file:" + str(files.store_password)]
    # apksigner caches password-file readers and consumes a line on each read.
    # When both passwords use the same file, omit --key-pass: apksigner first
    # tries the store password for the key. Reading that one-line file again
    # would hit EOF instead of reusing its password.
    if files.key_password.resolve() != files.store_password.resolve():
        command.extend(["--key-pass", "file:" + str(files.key_password)])
    command.extend(["--v1-signing-enabled", "false", "--v2-signing-enabled", "true",
                    "--v3-signing-enabled", "true", "--v4-signing-enabled", "false",
                    "--out", signed, aligned])
    return command


def sign_apk(source, output, policy, expected_version, files, tools):
    source, output = source.resolve(), output.absolute()
    if not source.is_file():
        raise ReleaseError("Unsigned release APK is missing.")
    if output.exists() or output.is_symlink():
        raise ReleaseError("Output already exists; choose a new APK filename.")
    if source == output.resolve():
        raise ReleaseError("Signed output must be a separate file from the unsigned input.")
    check_identity(policy, files, tools)
    inspect_manifest(source, policy, expected_version, tools)
    assert_unsigned(source, tools)
    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix=".seaside-sign-", dir=output.parent) as temporary:
        aligned = Path(temporary) / "aligned.apk"
        signed = Path(temporary) / "signed.apk"
        run_tool([tools.zipalign, "-f", "-P", "16", "4", source, aligned], "Release ZIP alignment")
        run_tool(signing_command(policy, files, tools, aligned, signed), "Release signing")
        report = verify_apk(signed, policy, expected_version, tools)
        # Same filesystem: publish only verified bytes, never overwrite an existing APK.
        signed.chmod(0o644)
        try:
            os.link(signed, output)
        except OSError as error:
            raise ReleaseError("Could not publish verified APK; existing files were preserved.") from error
    report["apk"] = str(output.resolve())
    return report


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=("preflight", "build", "sign", "verify", "inspect-unsigned"))
    parser.add_argument("--input", type=Path, help="unsigned input for sign; signed APK for verify")
    parser.add_argument("--output", type=Path, help="new signed APK path; existing files are never replaced")
    parser.add_argument("--gradle", default=os.environ.get("SEASIDE_GRADLE", "gradle"), help="Gradle executable for build")
    parser.add_argument("--gradle-arg", action="append", default=[], help="extra Gradle argument; use --gradle-arg=VALUE")
    args = parser.parse_args(argv)
    try:
        policy, expected = load_policy(), source_version()
        tools = toolchain(os.environ)
        if args.command in ("verify", "inspect-unsigned"):
            if args.input is None:
                raise ReleaseError(args.command + " requires --input with the APK to inspect.")
            inspector = verify_apk if args.command == "verify" else inspect_unsigned
            report = inspector(args.input, policy, expected, tools)
        else:
            files = signing_files(os.environ)
            check_identity(policy, files, tools)
            if args.command == "preflight":
                report = {"status": "Signing identity verified", "certificateSha256": policy.certificate}
            else:
                if args.output is None:
                    raise ReleaseError("build/sign requires --output with a new APK filename.")
                if args.command == "build":
                    run_tool([args.gradle, *args.gradle_arg, ":app:assembleRelease"], "Unsigned release build", cwd=ROOT)
                    args.input = ROOT / "app/build/outputs/apk/release/app-release-unsigned.apk"
                if args.input is None:
                    raise ReleaseError("sign requires --input with the unsigned release APK.")
                report = sign_apk(args.input, args.output, policy, expected, files, tools)
        print(json.dumps(report, indent=2))
        return 0
    except (ReleaseError, OSError) as error:
        # No subprocess stderr, passwords, keystore bytes, or environment values.
        print("Release blocked: " + str(error), file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
