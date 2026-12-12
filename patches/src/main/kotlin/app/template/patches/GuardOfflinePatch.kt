package app.template.patches.chatgpt

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile

/** Offline-only test. ARM64 and exact target version; not an audited security boundary. */
@Suppress("unused")
val guardOfflinePatch = patch(
    name = "Internal test: offline network guard",
    description = "Experimental ARM64 process guard; INTERNET remains removed, Xray not yet connected.",
    default = false,
) {
    compatibleWith(target)
    dependsOn(okHttpBridgePatch)
    execute {
        val out=resourceFile("lib/arm64-v8a/libguardtest.so")
        if(out.exists())throw PatchException("Existing guard library")
        val stream=object {}.javaClass.getResourceAsStream("/guard/arm64-v8a/libguardtest.so") ?: throw PatchException("Missing guard library")
        out.parentFile?.mkdirs()
        stream.use { input -> out.outputStream().use { output -> input.copyTo(output) } }
        Fingerprint(
            definingClass="Lyy8;",
            name="attachBaseContext",
            returnType="V",
            parameters=listOf("Landroid/content/Context;"),
        ).method.addInstruction(0,"invoke-static {p1}, Lapp/template/extension/GuardBootstrap;->start(Landroid/content/Context;)V")
    }
}
