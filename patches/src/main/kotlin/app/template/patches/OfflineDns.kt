package app.template.patches.chatgpt

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch

@Suppress("unused")
val offlineDns = patch {
    compatibleWith(target)
    execute {
        Fingerprint(
            definingClass = "Lrzw;",
            name = "a",
            returnType = "Ljava/util/List;",
            parameters = listOf("Ljava/lang/String;"),
        ).method.addInstructions(0, """
            new-instance v0, Ljava/net/UnknownHostException;
            invoke-direct {v0}, Ljava/net/UnknownHostException;-><init>()V
            throw v0
        """)
    }
}
