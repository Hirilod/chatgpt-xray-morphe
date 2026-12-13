package app.template.patches.chatgpt
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import org.w3c.dom.Element
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

val routedPreview = patch(name="ChatGPT Xray",default=true,
 description="ARM64: direct HTTPS without a profile or when stopped. Import JSON in Settings → Xray. Also select Clone app.") {
 compatibleWith(target)
 dependsOn(webViewOfflinePatch,adsCronetOfflinePatch,contentDescriptorGuard,valdiUrlConnectionPatch,urlConnectionPatch,xrayConfigPatch)
 execute {
  val purchases=Fingerprint(definingClass="Lcuq0;",name="e",returnType="V",parameters=listOf("Ljava/lang/String;")).method
  val purchaseInstructions=purchases.implementation!!.instructions
  val permissionChecks=purchaseInstructions.mapIndexedNotNull { index, instruction ->
   val ref=(instruction as? ReferenceInstruction)?.reference as? MethodReference
   if(ref?.name=="checkCallingOrSelfPermission" && ref.parameterTypes.map { it.toString() }==listOf("Ljava/lang/String;") && ref.returnType=="I") index else null
  }
  check(permissionChecks.size==1) { "Purchases permission check changed" }
  val permissionResult=purchaseInstructions[permissionChecks.single()+1] as? OneRegisterInstruction ?: error("Unexpected permission result")
  purchases.addInstruction(permissionChecks.single()+2,"const/4 v${permissionResult.registerA}, 0x0")
  val redirectBuilder=Fingerprint(definingClass="Lec7;",name="invoke",returnType="Ljava/lang/Object;",parameters=emptyList()).method
  val instructions=redirectBuilder.implementation!!.instructions
  val packageReads=instructions.mapIndexedNotNull { index, instruction ->
   val ref=(instruction as? ReferenceInstruction)?.reference as? MethodReference
   if(ref?.name=="getPackageName" && ref.parameterTypes.isEmpty() && ref.returnType=="Ljava/lang/String;") index else null
  }
  check(packageReads.size==2) { "Authentication redirect builder changed" }
  for(index in packageReads.asReversed()) {
   val result=instructions[index+1] as? OneRegisterInstruction ?: error("Unexpected package result")
   redirectBuilder.addInstruction(index+2,"const-string v${result.registerA}, \"com.openai.chatgpt\"")
  }
  val errorScreen=Fingerprint(definingClass="Le4m0;",name="invoke",returnType="Ljava/lang/Object;",parameters=listOf("Ljava/lang/Object;","Ljava/lang/Object;","Ljava/lang/Object;")).method
  val markers=errorScreen.implementation!!.instructions.mapIndexedNotNull { index, instruction ->
   val ref=(instruction as? ReferenceInstruction)?.reference as? StringReference
   if(ref?.string=="UntrustedNetworkCertificateScreen") index else null
  }
  check(markers.size==1) { "Certificate error screen changed" }
  errorScreen.addInstruction(markers.single(),"invoke-static {}, Lapp/template/extension/BridgeBootstrap;->certificateScreen()V")
  Fingerprint(definingClass="Lpapa/PerfAppComponentFactory;",name="instantiateApplication",returnType="Landroid/app/Application;",parameters=listOf("Ljava/lang/ClassLoader;","Ljava/lang/String;")).method.addInstructions(0,
   "invoke-static {p2}, Lapp/template/extension/GuardBootstrap;->applicationName(Ljava/lang/String;)Ljava/lang/String;\nmove-result-object p2")
  document("AndroidManifest.xml").use { doc ->
   val app=doc.getElementsByTagName("application").item(0) as Element
   app.setAttribute("android:label","ChatGPT Xray")
   app.setAttribute("android:allowBackup","false")
   app.setAttribute("android:debuggable","false")
   check(doc.getElementsByTagName("processes").length==0)
   val processes=doc.createElement("processes")
   val deny=doc.createElement("deny-permission")
   deny.setAttribute("android:name","android.permission.INTERNET")
   processes.appendChild(deny)
   processes.appendChild(doc.createElement("process"))
   val core=doc.createElement("process")
   core.setAttribute("android:process",":xray")
   val allow=doc.createElement("allow-permission")
   allow.setAttribute("android:name","android.permission.INTERNET")
   core.appendChild(allow)
   processes.appendChild(core)
   app.insertBefore(processes,app.firstChild)
   val permission=doc.createElement("uses-permission")
   permission.setAttribute("android:name","android.permission.INTERNET")
   doc.documentElement.insertBefore(permission,app)
  }
 }
}
