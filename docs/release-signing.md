# Release signing (Companion-Android)

Release APKs are signed in CI from four GitHub Actions secrets. The keystore is
decoded only into `$RUNNER_TEMP` and deleted after the build; it never touches the
repo. Without the secrets (forks, PRs from forks), `assembleRelease` still runs and
produces an **unsigned** APK, so CI doesn't fail.

> ⚠️ Back up the keystore and both passwords somewhere safe (a password manager).
> If you lose them you can't ship updates under the same app signature.

## 1. Generate the keystore (once, on Ko's machine)

Use JDK 17's `keytool`:

```bash
keytool -genkeypair -v \
  -keystore companion-release.jks \
  -storetype PKCS12 \
  -alias companion \
  -keyalg RSA -keysize 4096 \
  -validity 10000 \
  -dname "CN=Ko Kannadian, O=Companion, C=CA"
# prompts for the keystore password; with PKCS12 the key password is the same.
```

Keep `companion-release.jks` **outside** the repo (e.g. `~/keys/`). `.gitignore`
already blocks `*.jks`, `*.keystore`, `*.p12`, and `keystore.properties`.

## 2. Base64-encode it

```bash
# Linux
base64 -w0 companion-release.jks > companion-release.jks.b64
# macOS
base64 -i companion-release.jks | tr -d '\n' > companion-release.jks.b64
```

Delete the `.b64` file once you've pasted it into the secret.

## 3. Add the 4 secrets on GitHub

Go to **Repo → Settings → Secrets and variables → Actions → New repository secret**
(https://github.com/kokannadian-killa/Companion-Android/settings/secrets/actions):

| Secret                      | Value                                       |
|-----------------------------|---------------------------------------------|
| `RELEASE_KEYSTORE_BASE64`   | contents of `companion-release.jks.b64`     |
| `RELEASE_KEYSTORE_PASSWORD` | keystore password                           |
| `RELEASE_KEY_ALIAS`         | `companion` (or the alias you chose)        |
| `RELEASE_KEY_PASSWORD`      | key password (same as keystore for PKCS12)  |

Or with the GitHub CLI (Ko runs this; it isn't automated):

```bash
gh secret set RELEASE_KEYSTORE_BASE64 --repo kokannadian-killa/Companion-Android < companion-release.jks.b64
gh secret set RELEASE_KEYSTORE_PASSWORD --repo kokannadian-killa/Companion-Android
gh secret set RELEASE_KEY_ALIAS --repo kokannadian-killa/Companion-Android
gh secret set RELEASE_KEY_PASSWORD --repo kokannadian-killa/Companion-Android
```

## 4. Gradle config (for the Lead to merge into `app/build.gradle.kts`)

CI exports `RELEASE_KEYSTORE_PATH` (the decoded file in `$RUNNER_TEMP`) plus the
three password/alias secrets as env vars. Locally, Ko can export the same four
variables to build a signed release.

```kotlin
android {
    signingConfigs {
        create("release") {
            val ksPath = System.getenv("RELEASE_KEYSTORE_PATH")
            if (!ksPath.isNullOrBlank() && file(ksPath).exists()) {
                storeFile = file(ksPath)
                storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("RELEASE_KEY_ALIAS")
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            // Sign only when a keystore is provided, so forks/PRs build unsigned.
            val rel = signingConfigs.getByName("release")
            signingConfig = if (rel.storeFile != null) rel else null
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}
```

Groovy (`app/build.gradle`) equivalent:

```groovy
android {
    signingConfigs {
        release {
            def ksPath = System.getenv("RELEASE_KEYSTORE_PATH")
            if (ksPath && file(ksPath).exists()) {
                storeFile file(ksPath)
                storePassword System.getenv("RELEASE_KEYSTORE_PASSWORD")
                keyAlias System.getenv("RELEASE_KEY_ALIAS")
                keyPassword System.getenv("RELEASE_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            signingConfig signingConfigs.release.storeFile ? signingConfigs.release : null
        }
    }
}
```

## 5. Verify a signed APK

```bash
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --print-certs app-release.apk
```

Then run `tools/release-apk.sh --release --tag v0.1.0-m1` (or `--apk <file>`) for the
pre-publish checks. It prints the `gh release create` command but never runs it.
