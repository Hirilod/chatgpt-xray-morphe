package app.template.patches.chatgpt

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/** Version-specific prototype. Additional WebView construction paths may exist. */
val webViewOfflinePatch = patch(
 name = "Internal test: disable WebView networking",
 description = "Experimental; disables network loads at identified WebView constructors.",
 default = false,
) {
 compatibleWith(target)
 dependsOn(guardOfflinePatch)
 execute {
  for (lib in listOf("libbytehook.so", "libshadowhook.so", "libshadowhook_nothing.so", "libwebredirect.so")) {
   val out = resourceFile("lib/arm64-v8a/$lib")
   check(!out.exists()) { "Native library collision: $lib" }
   val input = object {}.javaClass.getResourceAsStream("/webredirect/arm64-v8a/$lib") ?: error("Missing $lib")
   out.parentFile?.mkdirs()
   input.use { source -> out.outputStream().use { source.copyTo(it) } }
  }
  val classes = listOf("but", "do0", "dyl", "es2", "ih61", "ks2", "kx5", "qmw", "qve", "tj2", "ul", "xqi", "dye", "i761", "jh61", "lk60", "mz70", "ohv0", "oi5", "qif0", "uw70", "wo7", "x6v0", "xc51", "xri")
  var sites = 0
  for (name in classes) {
   val clazz = mutableClassDefBy("L$name;")
   for (method in clazz.methods) {
    val instructions = method.implementation?.instructions ?: continue
    val targets = instructions.mapIndexedNotNull { index, insn ->
     val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference
     if (ref?.definingClass != "Landroid/webkit/WebView;" || ref.name != "<init>") null
     else {
      val reg = when (insn) {
       is FiveRegisterInstruction -> insn.registerC
       is RegisterRangeInstruction -> insn.startRegister
       else -> error("Unsupported WebView constructor instruction")
      }
      index to reg
     }
    }
    for ((index, reg) in targets.asReversed()) {
     method.addInstruction(index + 1, "invoke-static/range {v$reg .. v$reg}, Lapp/template/extension/WebViewNetworkGuard;->disable(Landroid/webkit/WebView;)V")
     sites++
    }
   }
  }
  check(sites >= 12) { "Expected WebView constructors were not found: $sites" }
  var resets = 0
  for (name in listOf("dz81", "ks2", "ql7", "ul")) {
   for (method in mutableClassDefBy("L$name;").methods) {
    val instructions = method.implementation?.instructions ?: continue
    val targets = instructions.mapIndexedNotNull { index, insn ->
     val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference
     if (ref?.definingClass != "Landroid/webkit/WebSettings;" || ref.name != "setBlockNetworkLoads") null
     else when (insn) {
      is FiveRegisterInstruction -> index to "invoke-static {v${insn.registerC}, v${insn.registerD}}, Lapp/template/extension/WebViewNetworkGuard;->enforce(Landroid/webkit/WebSettings;Z)V"
      is RegisterRangeInstruction -> index to "invoke-static/range {v${insn.startRegister} .. v${insn.startRegister + 1}}, Lapp/template/extension/WebViewNetworkGuard;->enforce(Landroid/webkit/WebSettings;Z)V"
      else -> error("Unsupported WebSettings instruction")
     }
    }
    for ((index, replacement) in targets.asReversed()) {method.replaceInstruction(index, replacement); resets++}
   }
  }
  check(resets >= 4) { "Expected WebSettings calls were not found" }
 }
}

