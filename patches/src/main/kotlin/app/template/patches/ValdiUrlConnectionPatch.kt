package app.template.patches.chatgpt
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.patch
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/** Version-specific Valdi HTTP transports. Does not alter authentication logic. */
val valdiUrlConnectionPatch = patch(name="Internal test: route Valdi URLConnection",default=false) {
 compatibleWith(target)
 dependsOn(imageUrlConnectionPatch)
 execute {
  val methods=listOf(
   Fingerprint(definingClass="Lb6u;",name="a",returnType="Lcom/snapchat/client/valdi_core/HTTPResponse;",parameters=emptyList()).method,
   Fingerprint(definingClass="Lk3x0;",name="a",returnType="V",parameters=emptyList()).method,
  )
  for(method in methods) {
   val targets=method.implementation!!.instructions.mapIndexedNotNull { i, insn ->
    val ref=(insn as? ReferenceInstruction)?.reference as? MethodReference
    if(ref?.definingClass!="Ljava/net/URL;"||ref.name!="openConnection"||ref.parameterTypes.isNotEmpty())null
    else when(insn){
     is FiveRegisterInstruction -> i to "invoke-static {v${insn.registerC}}, Lapp/template/extension/StrictUrlConnectionBridge;->open(Ljava/net/URL;)Ljava/net/URLConnection;"
     is RegisterRangeInstruction -> i to "invoke-static/range {v${insn.startRegister} .. v${insn.startRegister}}, Lapp/template/extension/StrictUrlConnectionBridge;->open(Ljava/net/URL;)Ljava/net/URLConnection;"
     else -> error("Unsupported URL.openConnection invocation")
    }
   }
   check(targets.size==1){"Valdi transport changed"}
   method.replaceInstruction(targets[0].first,targets[0].second)
  }
 }
}
