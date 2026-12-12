package app.template.patches.chatgpt
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/** Narrow defense for identified content input paths; not a whole-app IPC boundary. */
val contentDescriptorGuard = patch(name="Internal test: validate content descriptors",default=false) {
 compatibleWith(target)
 dependsOn(guardOfflinePatch)
 execute {
  val classes=listOf("g000","i600","kvp","lo01","m200","oo01","pep","q600","q771","qe50","qo01","tr61","z9a")
  val supported=setOf("openFileDescriptor","openAssetFileDescriptor","openTypedAssetFileDescriptor")
  var count=0
  for(name in classes) for(method in mutableClassDefBy("L$name;").methods) {
   val instructions=method.implementation?.instructions ?: continue
   val targets=instructions.mapIndexedNotNull { index, insn ->
    val ref=(insn as? ReferenceInstruction)?.reference as? MethodReference
    if(ref?.definingClass!="Landroid/content/ContentResolver;" || ref.name !in supported) null
    else {
     val signature="Landroid/content/ContentResolver;"+ref.parameterTypes.joinToString(""){it.toString()}
     val call=when(insn) {
      is FiveRegisterInstruction -> {
       val regs=listOf(insn.registerC,insn.registerD,insn.registerE,insn.registerF,insn.registerG).take(insn.registerCount).joinToString(", "){"v$it"}
       "invoke-static {$regs}, Lapp/template/extension/ContentDescriptorGuard;->${ref.name}($signature)${ref.returnType}"
      }
      is RegisterRangeInstruction -> "invoke-static/range {v${insn.startRegister} .. v${insn.startRegister+insn.registerCount-1}}, Lapp/template/extension/ContentDescriptorGuard;->${ref.name}($signature)${ref.returnType}"
      else -> error("Unsupported content resolver call")
     }
     index to call
    }
   }
   for((index,call) in targets.asReversed()){method.replaceInstruction(index,call);count++}
  }
  check(count>=15){"Expected content descriptor calls missing: $count"}
 }
}
