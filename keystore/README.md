# LifeOS release signing

`lifeos-release.keystore` is a locally generated PKCS#12 key used to sign release
builds. The matching `keystore.properties` is intentionally git-ignored, exactly as
in the Todo Planner and Shopping List projects.

Regenerate the key pair with:

```
keytool -genkeypair -v -keystore keystore/lifeos-release.keystore \
  -storetype PKCS12 -alias lifeos -keyalg RSA -keysize 4096 -validity 10000
```

Then create `keystore.properties` with `storeFile`, `storePassword`, `keyAlias`
and `keyPassword`. Without those files Gradle still builds, it just produces an
unsigned release APK.
