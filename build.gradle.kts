// The Android Gradle plugin pulls these in for the build only, none of them ship in the app.
// Pin the patched versions so the build classpath does not carry known vulnerabilities.
buildscript {
    dependencies {
        constraints {
            classpath("org.bouncycastle:bcprov-jdk18on:1.85") { because("security fixes") }
            classpath("org.bouncycastle:bcpkix-jdk18on:1.84") { because("security fixes") }
            classpath("org.bitbucket.b_c:jose4j:0.9.6") { because("security fixes") }
            classpath("org.jdom:jdom2:2.0.6.1") { because("security fixes") }
            classpath("com.google.guava:guava:33.7.2-android") { because("security fixes") }
            classpath("org.apache.commons:commons-lang3:3.18.0") { because("security fixes") }
            classpath("org.apache.httpcomponents:httpclient:4.5.13") { because("security fixes") }
        }
    }
}
