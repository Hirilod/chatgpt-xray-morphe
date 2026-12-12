package app.template.patches.chatgpt
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import org.w3c.dom.Element

val routedPreview = patch(name="Xray ARM64 preview (limited IPC protection)",default=true,
 description="Enables INTERNET for embedded Xray. Guard covers known transports only. No global IPC isolation.") {
 compatibleWith(target)
 dependsOn(webViewOfflinePatch,adsCronetOfflinePatch,contentDescriptorGuard,valdiUrlConnectionPatch,urlConnectionPatch,xrayConfigPatch)
 execute {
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
