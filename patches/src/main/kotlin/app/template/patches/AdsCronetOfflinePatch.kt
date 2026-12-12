package app.template.patches.chatgpt

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch

/** Version-specific ad-event Cronet transport; does not cover other Cronet clients. */
val adsCronetOfflinePatch = patch(
 name = "Internal test: disable advertising Cronet",
 description = "Disables the identified ad-event transport in this ChatGPT version.",
 default = false,
) {
 compatibleWith(target)
 dependsOn(guardOfflinePatch)
 execute {
  Fingerprint(definingClass="Lie0;", name="a", returnType="V", parameters=emptyList()).method.addInstruction(0, "return-void")
  Fingerprint(definingClass="Lie0;", name="b", returnType="Ljava/lang/Object;", parameters=listOf("Lzd0;", "Lbxp;")).method.addInstructions(0, "const/4 v0, 0x0\nreturn-object v0")
 }
}
