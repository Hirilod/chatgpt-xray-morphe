package app.template.patches.chatgpt
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.patch
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/** One audited HttpURLConnection GET factory, not every URLConnection in the app. */
val urlConnectionPatch = patch(name="Internal test: route URLConnection GET",default=false) {
 compatibleWith(target)
 dependsOn(guardOfflinePatch)
 execute {
  val method=Fingerprint(definingClass="Llr50;",name="d",returnType="Lq7b0;",parameters=listOf("I","I","Ljava/lang/String;")).method
  val targets=method.implementation!!.instructions.mapIndexedNotNull { i, insn ->
   val ref=(insn as? ReferenceInstruction)?.reference as? MethodReference
   if(ref?.definingClass!="Ljava/net/URL;"||ref.name!="openConnection"||ref.parameterTypes.isNotEmpty()) null
   else when(insn){
    is FiveRegisterInstruction -> i to "invoke-static {v${insn.registerC}}, Lapp/template/extension/UrlConnectionBridge;->open(Ljava/net/URL;)Ljava/net/HttpURLConnection;"
    is RegisterRangeInstruction -> i to "invoke-static/range {v${insn.startRegister} .. v${insn.startRegister}}, Lapp/template/extension/UrlConnectionBridge;->open(Ljava/net/URL;)Ljava/net/HttpURLConnection;"
    else -> error("Unsupported URL.openConnection invocation")
   }
  }
  check(targets.size==1){"GET factory changed"}
  method.replaceInstruction(targets[0].first,targets[0].second)
 }
}

val urlConnectionSmokeTest = patch(name="Internal test: URLConnection reflection",default=false) {
 compatibleWith(target)
 dependsOn(urlConnectionPatch)
 execute {
  Fingerprint(definingClass="Lcom/openai/chatgpt/app/MainApplication;",name="onCreate",returnType="V",parameters=emptyList()).method.addInstruction(0,"invoke-static {}, Lapp/template/extension/UrlConnectionBridge;->smokeTest()V")
 }
}
