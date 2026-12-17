# Repeatable Android release signing

## Release identity

The helper now has a dedicated release identity. Its **public** package, alias and
SHA-256 certificate fingerprint are pinned in `release-signing.json`. The
fingerprint is:

`aa0c53a056953149a095a6b2aee41bb74943beee5619328d54c911b3f742a7fd`

The keystore and password files must be restored from the privately retained
signing bundle and kept **outside this repository**. Never commit them, include
them in an Actions artifact, print them, or create a replacement identity merely
because the original files are unavailable. A certificate fingerprint is public;
it cannot recreate a lost signing key.

The earlier CI 3.43 and 3.44 installers were signed with different temporary debug
keys. The new identity cannot update an APK signed by either of those keys. It
establishes continuity for subsequent releases using this same identity; it does
not repair the old signatures. Export supported helper data before a necessary
helper reinstall. Do not uninstall Family Farm Seaside. Follow
`WORK_HANDOVER.md` for the confirmed certificates and backup limitations.

## Public build and private signing are separate

- `gradle :app:assembleDebug` remains available for local development. Its debug
  APK is not the stable release installer.
- `gradle :app:assembleRelease` builds a **nondebuggable, unsigned** staging APK at
  `app/build/outputs/apk/release/app-release-unsigned.apk`. The release build type
  explicitly has no Gradle signing configuration, so CI cannot silently use its
  temporary debug key. This unsigned APK cannot be installed.
- `python3 scripts/release_apk.py inspect-unsigned --input PATH` checks CI's
  unsigned APK for the expected package/version, no debug flag, no INTERNET
  permission and no signing material. It requires no private signing files.
- `python3 scripts/release_apk.py sign` signs a specific unsigned staging APK using
  the external identity, then verifies it before publishing the output file.
- `python3 scripts/release_apk.py build` or `gradle :app:verifiedReleaseApk` combines
  local release assembly with the protected signing path. Missing signing inputs
  block this path. There is no debug-key fallback.

For a CI-produced release, check out the exact source commit that produced the
artifact. Verify the downloaded archive against the CI artifact digest, extract
the unsigned APK, and sign those exact bytes. The script additionally compares
the APK's package and version against the public pin and `app/build.gradle`.
Version equality alone does not establish source provenance; retain the CI run,
source commit, archive digest and final APK digest in the release record.

## Required private inputs

Use Java 17 and Android build-tools 35. Set `JAVA_HOME` and either
`ANDROID_SDK_ROOT` or `ANDROID_HOME`. `SEASIDE_BUILD_TOOLS` can select an explicit
build-tools directory. Provide file paths, not password values:

```sh
export SEASIDE_KEYSTORE=/secure/farm-helper/seaside-release.p12
export SEASIDE_STORE_PASSWORD_FILE=/secure/farm-helper/store-password.txt
export SEASIDE_KEY_PASSWORD_FILE=/secure/farm-helper/store-password.txt
```

The PKCS12 identity uses the `seaside-release` alias. Its store and key password
files can be the same file. Each password file contains exactly one nonempty
line. When both paths resolve to the same file, the script asks `apksigner` to
reuse the store password for the key instead of reading a second line. For
different passwords, use separate files. On Unix, restrict all input files to
their owner (`chmod 600`). The
script resolves symlinks and rejects files located inside the repository.

```sh
python3 scripts/release_apk.py preflight
python3 scripts/release_apk.py sign \
  --input /downloads/Seaside-Farm-Helper-VERSION-unsigned.apk \
  --output /releases/Seaside-Farm-Helper-VERSION.apk
```

Replace `VERSION` with the current version. Output must be a new filename; an
existing installer is never overwritten. For local assembly, use:

```sh
python3 scripts/release_apk.py build \
  --gradle /path/to/gradle \
  --output /releases/Seaside-Farm-Helper-VERSION.apk
```

Extra Gradle options can be passed as repeated `--gradle-arg=VALUE` arguments.
`SEASIDE_GRADLE` supplies an alternative Gradle executable; `SEASIDE_PYTHON`
supplies the Python executable used by the Gradle verification tasks. These
settings do not change the required signing identity.

## Verification and failure behavior

The script checks the keystore certificate against the committed pin before
signing. Passwords are supplied to the Android tools using password-file options.
They are never put into process arguments by value. Tool failures are reported
without echoing subprocess output or private input contents.

The input must be an unsigned release APK. Debuggable APKs, mismatched package or
version, INTERNET permission, existing JAR signatures and APK signing blocks are
rejected. The output is aligned before signing, signed with v2 and v3 schemes,
and checked again for its package, version, permissions, alignment and exact
certificate. Only then is it published to the requested path. A failed check
leaves no new deliverable and preserves existing installers.

Anyone with the public policy and Android tools can verify a distributed APK;
private signing files are not required:

```sh
python3 scripts/release_apk.py verify \
  --input /releases/Seaside-Farm-Helper-VERSION.apk
python3 tests/release_signing_test.py
```

Successful signing/verification prints only public release metadata, including
the APK's SHA-256 digest and certificate fingerprint. Record those values with
the source commit and build evidence. A valid APK signature does not establish
successful operation on the user's phone.

## References

- [Android app signing and update identities](https://developer.android.com/studio/publish/app-signing)
- [Android apksigner options, password files and verification](https://developer.android.com/tools/apksigner)
- [Android zipalign: align before signing](https://developer.android.com/tools/zipalign)
