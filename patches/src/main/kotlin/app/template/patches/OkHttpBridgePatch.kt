package app.template.patches.chatgpt

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.patch

/** Experimental hook; depends on the offline-only scaffold, so it cannot route yet. */
@Suppress("unused")
val okHttpBridgePatch = patch(
    name = "Internal test: OkHttp Xray bridge",
    description = "Experimental OkHttp hook. Networking remains disabled; not a complete fail-closed implementation.",
    default = false,
) {
    compatibleWith(target)
    dependsOn(proxyDnsPatch)
    execute {
        Fingerprint(
            definingClass = "Lcom/openai/chatgpt/app/MainApplication;",
            name = "onCreate",
            returnType = "V",
            parameters = emptyList(),
        ).method.addInstruction(0, "invoke-static {p0}, Lapp/template/extension/BridgeBootstrap;->start(Landroid/content/Context;)V")
        Fingerprint(
            definingClass = "Ln5g0;",
            name = "<init>",
            returnType = "V",
            parameters = listOf("Li5g0;"),
        ).method.addInstruction(0, "invoke-static {p1}, Lapp/template/extension/OkHttpBridge;->configure(Ljava/lang/Object;)V")
    }
}
