"""Release failure cases without accessing the real release identity."""

import hashlib
import contextlib
import importlib.util
import io
import json
import os
from pathlib import Path
import struct
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
import zipfile


SPEC = importlib.util.spec_from_file_location("release_apk", Path(__file__).resolve().parents[1] / "scripts/release_apk.py")
release = importlib.util.module_from_spec(SPEC)
sys.modules[SPEC.name] = release
SPEC.loader.exec_module(release)


class ReleaseSigningTest(unittest.TestCase):
    def setUp(self):
        self.scratch = tempfile.TemporaryDirectory(prefix="seaside-signing-tests-")
        self.directory = Path(self.scratch.name)
        self.root = self.directory / "repo"
        (self.root / "app").mkdir(parents=True)
        (self.root / "app/build.gradle").write_text("defaultConfig { applicationId 'com.seaside.helper'; versionCode 60; versionName '3.45' }")
        self.certificate = b"synthetic public certificate for unit tests"
        self.policy = release.Policy("com.seaside.helper", "seaside-release", hashlib.sha256(self.certificate).hexdigest())
        self.tools = release.Tools(*(Path("/tool") / name for name in ("apksigner", "zipalign", "aapt", "keytool")))
        self.version = (60, "3.45")
        self.environment = {}
        for name, filename, content in [
            ("SEASIDE_KEYSTORE", "test-only.p12", b"synthetic keystore placeholder"),
            ("SEASIDE_STORE_PASSWORD_FILE", "store.txt", b"test password value\n"),
            ("SEASIDE_KEY_PASSWORD_FILE", "key.txt", b"test key password\n"),
        ]:
            file = self.directory / filename
            file.write_bytes(content)
            file.chmod(0o600)
            self.environment[name] = str(file)
        self.files = release.signing_files(self.environment, self.root)

    def tearDown(self):
        self.scratch.cleanup()

    def result(self, content=b"", code=0):
        return subprocess.CompletedProcess([], code, content, b"")

    def apk(self, name="unsigned.apk", extra=None):
        path = self.directory / name
        with zipfile.ZipFile(path, "w") as archive:
            archive.writestr("AndroidManifest.xml", "unit-test manifest placeholder")
            if extra:
                archive.writestr(extra, "synthetic signature")
        return path

    def badging(self, package="com.seaside.helper", version=60, name="3.45", debug=False):
        value = f"package: name='{package}' versionCode='{version}' versionName='{name}'\n"
        return value + ("application-debuggable\n" if debug else "")

    def inspect(self, badging, permissions=""):
        with patch.object(release, "run_tool", side_effect=[self.result(badging.encode()), self.result(permissions.encode())]):
            release.inspect_manifest(Path("app.apk"), self.policy, self.version, self.tools)

    def test_source_version_is_read_from_current_source(self):
        self.assertEqual(release.source_version(self.root), self.version)

    def test_policy_requires_complete_public_pin(self):
        data = {"schemaVersion": 1, "packageName": "com.seaside.helper", "keyAlias": "seaside-release", "certificateSha256": self.policy.certificate}
        policy_file = self.root / "release-signing.json"
        policy_file.write_text(json.dumps(data))
        self.assertEqual(release.load_policy(self.root), self.policy)
        data["certificateSha256"] = "not-a-certificate"
        policy_file.write_text(json.dumps(data))
        with self.assertRaises(release.ReleaseError):
            release.load_policy(self.root)

    def test_missing_password_is_rejected(self):
        self.environment.pop("SEASIDE_KEY_PASSWORD_FILE")
        with self.assertRaisesRegex(release.ReleaseError, "SEASIDE_KEY_PASSWORD_FILE"):
            release.signing_files(self.environment, self.root)

    def test_empty_and_multiline_password_files_are_rejected(self):
        for content in (b"", b"\n", b"first\nsecond\n", b"first\x00second"):
            with self.subTest(content=content):
                self.files.store_password.write_bytes(content)
                with self.assertRaises(release.ReleaseError):
                    release.signing_files(self.environment, self.root)

    @unittest.skipUnless(os.name == "posix", "Unix private-file permissions")
    def test_world_readable_password_is_rejected(self):
        self.files.store_password.chmod(0o644)
        with self.assertRaisesRegex(release.ReleaseError, "private to its owner"):
            release.signing_files(self.environment, self.root)

    def test_repository_secret_and_external_symlink_to_it_are_rejected(self):
        inside = self.root / "accidental-password.txt"
        inside.write_bytes(b"test-only value")
        inside.chmod(0o600)
        link = self.directory / "external-link"
        link.symlink_to(inside)
        for candidate in (inside, link):
            self.environment["SEASIDE_STORE_PASSWORD_FILE"] = str(candidate)
            with self.assertRaisesRegex(release.ReleaseError, "outside the repository"):
                release.signing_files(self.environment, self.root)

    def test_wrong_certificate_is_rejected_before_signing(self):
        with patch.object(release, "run_tool", return_value=self.result(b"different certificate")):
            with self.assertRaisesRegex(release.ReleaseError, "differs from the committed"):
                release.check_identity(self.policy, self.files, self.tools)

    def test_matching_certificate_uses_password_file_arguments(self):
        with patch.object(release, "run_tool", return_value=self.result(self.certificate)) as run:
            release.check_identity(self.policy, self.files, self.tools)
        command = [str(value) for value in run.call_args.args[0]]
        self.assertIn("-storepass:file", command)
        self.assertNotIn("test password value", command)

    def test_shared_password_file_is_read_only_once(self):
        files = release.SigningFiles(self.files.keystore, self.files.store_password, self.files.store_password)
        command = release.signing_command(self.policy, files, self.tools, Path("aligned.apk"), Path("signed.apk"))
        self.assertNotIn("--key-pass", command)
        self.assertEqual(command.count("file:" + str(self.files.store_password)), 1)
        self.assertIn("--ks-pass", command)

    def test_distinct_key_password_file_is_passed_by_file(self):
        command = release.signing_command(self.policy, self.files, self.tools, Path("aligned.apk"), Path("signed.apk"))
        self.assertIn("--key-pass", command)
        self.assertEqual(command[command.index("--key-pass") + 1], "file:" + str(self.files.key_password))
        self.assertNotIn("test key password", command)

    def test_failing_tool_output_does_not_leak(self):
        failed = subprocess.CompletedProcess([], 1, b"secret stdout", b"secret stderr")
        with patch.object(release.subprocess, "run", return_value=failed):
            with self.assertRaises(release.ReleaseError) as failure:
                release.run_tool(["tool"], "Signing")
        self.assertEqual(str(failure.exception), "Signing failed (exit 1).")

    def test_wrong_package_and_version_are_rejected(self):
        for badging in (self.badging(package="com.other.app"), self.badging(version=59), self.badging(name="3.44")):
            with self.subTest(badging=badging):
                with self.assertRaises(release.ReleaseError):
                    self.inspect(badging)

    def test_debuggable_and_internet_permission_are_rejected(self):
        with self.assertRaisesRegex(release.ReleaseError, "debuggable"):
            self.inspect(self.badging(debug=True))
        with self.assertRaisesRegex(release.ReleaseError, "INTERNET"):
            self.inspect(self.badging(), "uses-permission: name='android.permission.INTERNET'")
        self.inspect(self.badging(), "uses-permission: name='android.permission.ACCESS_NETWORK_STATE'")

    def test_unsigned_archive_accepted_only_on_normal_no_signature_result(self):
        apk = self.apk()
        with patch.object(release, "run_tool", return_value=self.result(code=1)):
            release.assert_unsigned(apk, self.tools)
        for code in (0, 2):
            with patch.object(release, "run_tool", return_value=self.result(code=code)):
                with self.assertRaises(release.ReleaseError):
                    release.assert_unsigned(apk, self.tools)

    def test_ci_unsigned_inspection_needs_no_private_files(self):
        with patch.object(release, "load_policy", return_value=self.policy), patch.object(release, "source_version", return_value=self.version), patch.object(release, "toolchain", return_value=self.tools), patch.object(release, "signing_files", side_effect=AssertionError("CI must not load signing files")), patch.object(release, "inspect_unsigned", return_value={"signed": False}) as inspect, contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(release.main(["inspect-unsigned", "--input", "ci-unsigned.apk"]), 0)
        inspect.assert_called_once_with(Path("ci-unsigned.apk"), self.policy, self.version, self.tools)

    def test_existing_jar_signature_is_rejected_even_if_invalid(self):
        apk = self.apk(extra="META-INF/OLDKEY.RSA")
        with self.assertRaisesRegex(release.ReleaseError, "JAR signing"):
            release.assert_unsigned(apk, self.tools)

    def test_existing_apk_signing_block_is_rejected_even_if_invalid(self):
        apk = self.apk()
        data = apk.read_bytes()
        end_offset = data.rfind(b"PK\x05\x06")
        end = list(struct.unpack_from("<4s4H2LH", data, end_offset))
        directory = end[6]
        marker = b"invalid signing block APK Sig Block 42"
        end[6] += len(marker)
        data = data[:directory] + marker + data[directory:end_offset] + struct.pack("<4s4H2LH", *end)
        apk.write_bytes(data)
        with self.assertRaisesRegex(release.ReleaseError, "signing block"):
            release.assert_unsigned(apk, self.tools)

    def test_unsigned_and_wrong_certificate_are_rejected_by_release_verify(self):
        apk = self.apk()
        wrong = "Signer #1 certificate SHA-256 digest: " + "0" * 64 + "\n"
        with patch.object(release, "inspect_manifest"), patch.object(release, "run_tool", return_value=self.result(wrong.encode())):
            with self.assertRaisesRegex(release.ReleaseError, "certificate does not match"):
                release.verify_apk(apk, self.policy, self.version, self.tools)
        with patch.object(release, "inspect_manifest"), patch.object(release, "run_tool", side_effect=release.ReleaseError("Signature verification failed")):
            with self.assertRaises(release.ReleaseError):
                release.verify_apk(apk, self.policy, self.version, self.tools)

    def test_existing_deliverable_is_preserved(self):
        source, output = self.apk(), self.directory / "release.apk"
        output.write_bytes(b"previous verified deliverable")
        with self.assertRaisesRegex(release.ReleaseError, "already exists"):
            release.sign_apk(source, output, self.policy, self.version, self.files, self.tools)
        self.assertEqual(output.read_bytes(), b"previous verified deliverable")

    def test_failed_final_verification_does_not_publish_apk(self):
        source, output = self.apk(), self.directory / "release.apk"

        def tool(arguments, label):
            if label == "Release ZIP alignment":
                Path(arguments[-1]).write_bytes(b"aligned input")
            if label == "Release signing":
                Path(arguments[arguments.index("--out") + 1]).write_bytes(b"badly signed result")
            return self.result()

        with patch.object(release, "check_identity"), patch.object(release, "inspect_manifest"), patch.object(release, "assert_unsigned"), patch.object(release, "run_tool", side_effect=tool), patch.object(release, "verify_apk", side_effect=release.ReleaseError("Wrong output certificate")):
            with self.assertRaisesRegex(release.ReleaseError, "Wrong output certificate"):
                release.sign_apk(source, output, self.policy, self.version, self.files, self.tools)
        self.assertFalse(output.exists())
        self.assertFalse(list(self.directory.glob(".seaside-sign-*")))


if __name__ == "__main__":
    unittest.main()
