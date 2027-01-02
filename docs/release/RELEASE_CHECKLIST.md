# MoodMark Release Checklist

This document outlines the standard release checklist for publishing public versions of MoodMark.

## 1. Pre-Release Versioning & Code Hygiene
- [ ] Verify `versionCode` and `versionName` in `app/build.gradle.kts`.
- [ ] Ensure all unit tests pass successfully (`./gradlew testDebugUnitTest`).
- [ ] Run static analysis and lint checks.

## 2. Release Signing & Credentials
- [ ] Configure release signing keystore properties securely in local environment (`local.properties` or environment variables).
- [ ] Never commit signing keystores or passwords to version control.

## 3. Build & Artifact Verification
- [ ] Assemble release APK/AAB:
  ```bash
  ./gradlew assembleRelease
  ```
- [ ] Locate signed output APK in `app/build/outputs/apk/release/`.
- [ ] Generate SHA-256 checksum for verification:
  ```bash
  Get-FileHash -Path app/build/outputs/apk/release/app-release.apk -Algorithm SHA256
  ```

## 4. Installation & Upgrade Testing
- [ ] Perform clean installation on a physical test device running target Android versions (Android 13/14+).
- [ ] Perform upgrade testing over the previous stable release.
- [ ] Verify database migrations (Room migrations 1 through 8).
- [ ] Verify background media playback, notifications, and media session controls.

## 5. GitHub Release Publication
- [ ] Tag release commit in Git (e.g. `v1.0.0`).
- [ ] Push tag to GitHub (`git push origin v1.0.0`).
- [ ] Draft new GitHub Release corresponding to the tag.
- [ ] Attach signed release APK and generated SHA-256 checksum.
- [ ] Populate release notes using `RELEASE_NOTES_TEMPLATE.md`.
