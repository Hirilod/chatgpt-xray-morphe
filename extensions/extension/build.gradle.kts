extension {
    name = "extensions/extension.mpe"
}

android {
    namespace = "app.template.extension"
}

dependencies {
    implementation("com.bytedance:bytehook:1.1.2")
    implementation(files("libs/libXray.aar"))
    implementation(files("../../urlconnection-shaded/build/libs/urlconnection-shaded.jar"))
}

