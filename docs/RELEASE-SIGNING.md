# Release signing

How to sign a Companion **release** APK or AAB for Play. Debug builds are unchanged: they keep using the Android Debug certificate and ignore these settings.

The keystore is **never** in the git repo. `.gitignore` already excludes `*.jks`, `*.keystore`, `keystore.properties` and `signing.properties`. If any credential is missing, or the keystore file is not there, `assemblePlayRelease` / `bundlePlayRelease` still succeed and produce an **unsigned** artifact, with a Gradle warning that points here.

Play distributes the app with **Play App Signing**. For a new app, Play is automatically enrolled and Google holds the **app signing key**. You sign the AAB with an **upload key** (RSA, 2048-bit or more) and register that key with Play. If you lose the upload key, Play can issue a new one because Google still has the app signing key. Back the upload key up anyway — resetting it is a process, and you should not need it. See [Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en).

This does not change app permissions or [DATA_SAFETY.md](DATA_SAFETY.md).

## Secrets Ko must add (GitHub Actions)

On **[kokannadian-killa/Companion-Android](https://github.com/kokannadian-killa/Companion-Android)**:

**Settings › Secrets and variables › Actions › New repository secret**

Add these four repository secrets (Actions secrets, not Dependabot or Codespaces):

| Secret name | What it holds |
|---|---|
| `KOKOMPANION_KEYSTORE_BASE64` | The upload-key keystore file (`*.jks` or `*.keystore`), encoded as a single line of Base64. Not the password. |
| `KOKOMPANION_KEYSTORE_PASSWORD` | The keystore (store) password. |
| `KOKOMPANION_KEY_ALIAS` | The key alias inside the keystore (for example `kokompanion-upload`). |
| `KOKOMPANION_KEY_PASSWORD` | The key password. Often the same as the store password, but only if you set it that way when you created the key. |

CI reads them only to sign a release. It decodes the keystore into `$RUNNER_TEMP` when `KOKOMPANION_KEYSTORE_BASE64` is non-empty, and never prints the values. Pull requests from forks, and any run where the secrets are absent or empty, skip the signed release step and still pass. Do not put these values in the repo, in an issue, or in a PR comment.

### Encode the keystore for the Base64 secret

On Linux (GNU `base64`):

```bash
base64 -w0 /path/to/kokompanion-upload.jks
```

On macOS:

```bash
base64 -i /path/to/kokompanion-upload.jks | tr -d '\n'
```

Copy the one-line output into the `KOKOMPANION_KEYSTORE_BASE64` secret. Do not commit the keystore or the encoded string.

## Sign locally

Same names as environment variables **or** as Gradle properties. The environment variable wins if both are set. A relative `KOKOMPANION_KEYSTORE_PATH` is resolved from the **repository root**.

Environment (current shell only):

```bash
export KOKOMPANION_KEYSTORE_PATH=/path/to/kokompanion-upload.jks
export KOKOMPANION_KEYSTORE_PASSWORD='…'
export KOKOMPANION_KEY_ALIAS=kokompanion-upload
export KOKOMPANION_KEY_PASSWORD='…'
./gradlew :app:assemblePlayRelease    # APK
./gradlew :app:bundlePlayRelease      # AAB for Play
```

Or, in **`~/.gradle/gradle.properties`** (your machine, not the project's `gradle.properties`, which is committed):

```properties
KOKOMPANION_KEYSTORE_PATH=/path/to/kokompanion-upload.jks
KOKOMPANION_KEYSTORE_PASSWORD=…
KOKOMPANION_KEY_ALIAS=kokompanion-upload
KOKOMPANION_KEY_PASSWORD=…
```

Keep that file private (`chmod 600`). Never add these lines to the repo.

`directRelease` is disabled, so `assembleRelease` / `bundleRelease` build the **play** flavor only. Debug tasks (`assembleDebug`, `assemblePlayDebug`, …) do not use this signing config.

## Check a signed APK or AAB

APK (`apksigner` comes with Android build-tools):

```bash
apksigner verify --print-certs app/build/outputs/apk/play/release/app-play-release.apk
```

A signed APK prints `Verified using v2` / `v3` (and possibly v1) and the upload-key certificate. An unsigned APK fails verification (or is named `app-play-release-unsigned.apk`). It must **not** show the Android Debug certificate (`C=US, O=Android, CN=Android Debug`) — that is only for debug builds.

AAB:

```bash
jarsigner -verify -verbose -certs app/build/outputs/bundle/playRelease/app-play-release.aab
```

`jarsigner` should report `jar verified`. Play still re-signs what users install with the app signing key.

## Create an upload key (once)

Do this on your own machine, not in the repo and not on the shared build box. Example:

```bash
keytool -genkeypair -v \
  -keystore kokompanion-upload.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias kokompanion-upload
```

You will be asked for the store password, key password, and certificate name fields. Use RSA 2048-bit or more so Play will accept it as an upload key. Then add the four GitHub secrets above, and keep an offline backup of `kokompanion-upload.jks` and the passwords.

## Backup and what not to do

- Back up the keystore and both passwords somewhere durable and private (not this repository, not chat, not CI logs).
- Never commit a `.jks`, `.keystore`, password, Base64 keystore blob, or a `gradle.properties` that contains the values above.
- Do not reuse the Android Debug certificate for Play.
- Do not generate a “throwaway” upload key for Play and then throw it away — that is the key you will sign every future AAB with, until you formally reset it in Play Console.

Store listing, application id (**C2**) and billing product id (**C11**) are still required before a Play upload; this page only covers signing. See [PLAY_SUBMISSION.md](PLAY_SUBMISSION.md) and [PLAY-CONSOLE-RUNBOOK.md](PLAY-CONSOLE-RUNBOOK.md).
