# Signing & Releasing Halftone for Android TV

Every release APK should be signed with the **same release keystore** so users can upgrade (`v0.1.0` -> `v0.2.0` -> ...) in place without uninstalling (which would wipe settings).

## 1. Create a release keystore (once, locally)

```sh
keytool -genkeypair -v \
  -keystore halftone-release.keystore \
  -alias halftone \
  -keyalg RSA -keysize 2048 -validity 10000
```

Keep `halftone-release.keystore` somewhere safe outside the repository (`.gitignore` excludes `*.keystore` and `*.jks`).

## 2. Configure GitHub Actions Secrets

In **GitHub -> Settings -> Secrets and variables -> Actions**, add these 4 repository secrets:

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | Output of `base64 -w0 halftone-release.keystore` (on macOS: `base64 -i halftone-release.keystore`) |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | `halftone` (or the alias you chose) |
| `KEY_PASSWORD` | Key password |

## 3. Cut a release

1. Update `VERSION_NAME` and `VERSION_CODE` in `version.properties`.
2. Merge via PR and ensure `main` CI is green.
3. Push a matching tag:

```sh
git tag -a v0.1.0 -m "Halftone Android TV v0.1.0"
git push origin v0.1.0
```

The `.github/workflows/release.yml` workflow verifies the tag matches `version.properties`, runs unit tests, builds `Halftone-AndroidTV-<TAG>.apk`, and publishes the GitHub Release (`v0.*` tags are marked as pre-releases).

> **Fallback for early `v0.x` pre-releases:** If the 4 signing secrets are not yet configured when a tag is pushed, the workflow builds an installable pre-release APK signed with a standard debug certificate and notes that in the release description. Configure the 4 secrets before distributing long-lived builds so future upgrades stay seamless.
