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

## Check reproducibility for F-Droid

Start from a clean checkout of the exact commit used to build the signed APK.
Leave out `keystore.properties`. Set `SIGNED_APK` to the absolute path of the
signed APK outside the checkout and check its certificate as described above.
You don't need the signing key.

Use JDK 21, Android SDK Platform 37.2, and the Gradle wrapper. The local
check used Android Build Tools 36.0.0 and `apksigcopier` 1.1.1. With
[`apksigcopier`](https://github.com/obfusk/apksigcopier) on your PATH, run

```sh
export PATH="$ANDROID_HOME/build-tools/36.0.0:$PATH"
unsigned=app/build/outputs/apk/release/app-release-unsigned.apk
./gradlew --no-build-cache --no-configuration-cache :app:assembleRelease &&
  apksigcopier compare --unsigned "$SIGNED_APK" "$unsigned"
```

The comparison copies the signature onto a temporary copy of the rebuilt APK
and checks it with `apksigner`. Exit status zero means the signature verified.
To check for byte-for-byte equality as well, run

```sh
apksigcopier copy "$SIGNED_APK" "$unsigned" app/build/reproduced.apk &&
  cmp "$SIGNED_APK" app/build/reproduced.apk
```

Repeat this check for each release. [F-Droid](https://f-droid.org/en/docs/Reproducible_Builds/)
also needs to reproduce the APK in its own build environment.
