plugins {
    java
    id("com.gradleup.shadow") version "9.3.0"
}
repositories { mavenCentral() }
dependencies { implementation("com.squareup.okhttp3:okhttp:4.12.0") }
tasks.shadowJar {
    archiveFileName.set("urlconnection-shaded.jar")
    relocate("okhttp3", "app.template.shaded.okhttp3")
    relocate("okio", "app.template.shaded.okio")
    relocate("kotlin", "app.template.shaded.kotlin")
    relocate("org.jetbrains.annotations", "app.template.shaded.annotations")
    relocate("org.intellij.lang.annotations", "app.template.shaded.intellij.annotations")
    exclude("META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA")
}
