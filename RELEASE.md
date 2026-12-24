# Signing a release APK

Run the commands from the repository root. Without `keystore.properties`,
`./gradlew :app:assembleRelease` produces `app-release-unsigned.apk` in
`app/build/outputs/apk/release/`. CI needs no signing credentials.

## Set up the key once

For updates, reuse the existing signing key. For a first release, follow
[Android's command-line signing guide](https://developer.android.com/build/building-cmdline#sign_cmdline)
to generate a key outside the checkout. For example, on Linux or macOS run

```sh
umask 077
mkdir -p "$HOME/keys"
keytool -genkeypair -storetype PKCS12 -keystore "$HOME/keys/kaladroid-release.keystore" \
  -alias kaladroid -keyalg RSA -keysize 3072 -validity 10000
```

Enter passwords at the prompts. Back up the keystore and retain the passwords
in a password manager. Never commit the keystore or credentials.

## Configure Gradle

If you have no local configuration yet, run

```sh
(umask 077 && cp -n keystore.properties.example keystore.properties)
```

Edit the ignored `keystore.properties` locally. Set `storeFile` to the absolute
keystore path, `keyAlias` to the entry name, and `storePassword` and `keyPassword`
to their respective passwords. For the PKCS12 key above,
use the store password for both. Escape literal backslashes as `\\` in this
Java properties file. Missing or blank values stop Gradle during configuration,
including for debug builds.

## Build and verify

Use the installed Android SDK Build Tools version in the path below.

```sh
./gradlew :app:assembleRelease &&
  "$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --verbose --print-certs \
    app/build/outputs/apk/release/app-release.apk
```

Before distributing the APK, compare the SHA-256 certificate fingerprint from
[apksigner](https://developer.android.com/tools/apksigner) with the expected
release certificate. To inspect the example keystore's certificate, run

```sh
keytool -list -v -keystore "$HOME/keys/kaladroid-release.keystore" -alias kaladroid
```
