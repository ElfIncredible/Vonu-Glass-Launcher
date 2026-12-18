# Releasing (maintainers)

Releases are built and signed by GitHub Actions and published on the Releases page. The installers always download
`releases/latest/download/vonu-glass-launcher.apk`, checked against its `.sha256` file.

## One-time setup: the signing key

Every release must be signed with the same key, or TVs cannot update. The key lives only in GitHub secrets and in
your own safe backup, never in the repository.

1. Create a key (or use the one Claude created for you in `release-signing/` on your PC, which is not committed):

   ```sh
   keytool -genkeypair -v -keystore vonu-release.jks -alias vonu -keyalg RSA -keysize 4096 -validity 10000
   base64 -w0 vonu-release.jks > vonu-release.jks.base64     # on Windows: certutil -encode, then remove the header lines
   ```

2. On GitHub: **Settings → Secrets and variables → Actions → New repository secret**, and add:

   | Name | Value |
   | --- | --- |
   | `VONU_KEYSTORE_BASE64` | the contents of `vonu-release.jks.base64` |
   | `VONU_KEYSTORE_PASSWORD` | the keystore password |
   | `VONU_KEY_ALIAS` | `vonu` |
   | `VONU_KEY_PASSWORD` | the key password |

3. Keep `vonu-release.jks` and its passwords backed up somewhere safe and private. If the key is lost, people must
   uninstall and reinstall to get updates. If it leaks, anyone could publish updates that TVs would accept.

## Publishing a release

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Push a tag: `git tag v1.2.0 && git push origin v1.2.0` (or Actions → Release → Run workflow).
3. The Release workflow builds, signs and attaches `vonu-glass-launcher.apk` and its checksum.
