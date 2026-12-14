# Release signing key

Every Stickies APK must be signed with the same key. Android only installs an update over an
existing app when the signatures match; with a different key, friends would have to uninstall
first and would lose their notes. **If the key is lost it cannot be recovered.**

## What and where

| File | Contents |
|---|---|
| `keystore/stickies-release.jks` | The key itself (PKCS12, RSA 4096, alias `stickies`, valid until 2056). |
| `keystore.properties` | Path, alias and password used by Gradle. |

Both are listed in `.gitignore` and are never committed. `app/build.gradle.kts` reads
`keystore.properties` when it exists; without it, `assembleRelease` produces an unsigned APK.

Certificate fingerprint (SHA-256), to check that a key or an APK is the right one:

```
9d:97:48:12:8f:7f:8b:6c:f0:f6:26:aa:bd:b5:93:43:8f:43:47:71:ab:6f:c0:80:f7:80:fc:10:77:0e:b4:bb
```

Check an APK with
`apksigner verify --print-certs Stickies-1.0.0.apk`
and a keystore with
`keytool -list -v -keystore keystore/stickies-release.jks`.

## Backing it up

Keep **both files**, plus the password, in at least two places that aren't this repository:

1. **Password manager** (1Password, Bitwarden, etc.): create an item "Stickies signing key",
   attach `stickies-release.jks` and `keystore.properties`, and paste the password into the
   password field. This is the main copy.
2. **An offline copy**: an encrypted USB stick or an encrypted disk image. For example,
   `zip -e stickies-key.zip keystore/stickies-release.jks keystore.properties` and keep the
   zip somewhere other than your laptop's main drive. Don't put the unencrypted `.jks` in
   ordinary cloud storage or email.

Test a backup once by restoring it into a fresh clone and running
`./gradlew assembleRelease`, then compare the fingerprint above.

## Building a release on a new machine

```sh
git clone https://github.com/kjflatts/post-it.git && cd post-it
mkdir keystore && cp /path/to/backup/stickies-release.jks keystore/
cp /path/to/backup/keystore.properties .
./gradlew assembleRelease
```
