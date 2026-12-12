package app.template.patches.chatgpt
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.patch
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/** Exact-version image URL loader only. Local file/content URLs remain local. */
val imageUrlConnectionPatch = patch(name="Internal test: route image URLConnection",default=false) {
 compatibleWith(target)
 dependsOn(guardOfflinePatch)
 execute {
  val method=Fingerprint(definingClass="Lkie;",name="s",returnType="Ljava/lang/Object;",parameters=listOf("Landroid/graphics/BitmapFactory\$Options;","Ljava/net/URL;","Lbxp;")).method
  val targets=method.implementation!!.instructions.mapIndexedNotNull { i, insn ->
   val ref=(insn as? ReferenceInstruction)?.reference as? MethodReference
   if(ref?.definingClass!="Ljava/net/URL;"||ref.name!="openConnection"||ref.parameterTypes.isNotEmpty())null
   else when(insn){
    is FiveRegisterInstruction -> i to "invoke-static {v${insn.registerC}}, Lapp/template/extension/StrictUrlConnectionBridge;->open(Ljava/net/URL;)Ljava/net/URLConnection;"
    is RegisterRangeInstruction -> i to "invoke-static/range {v${insn.startRegister} .. v${insn.startRegister}}, Lapp/template/extension/StrictUrlConnectionBridge;->open(Ljava/net/URL;)Ljava/net/URLConnection;"
    else -> error("Unsupported URL.openConnection invocation")
   }
  }
  check(targets.size==1){"Image URL loader changed"}
  method.replaceInstruction(targets[0].first,targets[0].second)
 }
}
val imageUrlConnectionSmokeTest = patch(name="Internal test: image URLConnection adapter",default=false) {
 compatibleWith(target)
 dependsOn(imageUrlConnectionPatch)
 execute {Fingerprint(definingClass="Lcom/openai/chatgpt/app/MainApplication;",name="onCreate",returnType="V",parameters=emptyList()).method.addInstruction(0,"invoke-static {}, Lapp/template/extension/StrictUrlConnectionBridge;->smokeTest()V")}
}
