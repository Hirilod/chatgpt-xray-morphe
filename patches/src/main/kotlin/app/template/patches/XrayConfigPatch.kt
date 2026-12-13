package app.template.patches.chatgpt
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import org.w3c.dom.Element
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.util.smali.ExternalLabel
import app.morphe.patcher.patch.resourceFile

/** Experimental configuration UI; does not enable internet in the clone. */
val xrayConfigPatch = patch {
 compatibleWith(target)
 dependsOn(guardOfflinePatch)
 execute {
  document("AndroidManifest.xml").use { doc ->
   val app=doc.getElementsByTagName("application").item(0) as Element
   val activity=doc.createElement("activity")
   activity.setAttribute("android:name","app.template.extension.XrayConfigActivity")
   activity.setAttribute("android:exported","false")
   activity.setAttribute("android:label","Xray")
   app.appendChild(activity)
  }
  document("res/values/strings.xml").use { doc ->
   val entry=doc.createElement("string")
   entry.setAttribute("name","local_xray_title")
   entry.textContent="Xray"
   doc.documentElement.appendChild(entry)
  }
  document("res/xml/shortcuts.xml").use { doc ->
   val shortcut=doc.createElement("shortcut")
   shortcut.setAttribute("android:shortcutId","local_xray_settings")
   shortcut.setAttribute("android:shortcutShortLabel","@string/local_xray_title")
   shortcut.setAttribute("android:enabled","true")
   val launch=doc.createElement("intent")
   launch.setAttribute("android:action","android.intent.action.VIEW")
   launch.setAttribute("android:targetPackage","com.openai.chatgpt.morphe")
   launch.setAttribute("android:targetClass","app.template.extension.XrayConfigActivity")
   shortcut.appendChild(launch)
   doc.documentElement.appendChild(shortcut)
  }
  Fingerprint(definingClass="Lrgt0;",name="b",returnType="V").method.apply {
   addInstructions(0,"invoke-static/range {p0 .. p4}, Lapp/template/extension/BridgeBootstrap;->guest(Ljava/lang/Object;Ljava/lang/String;ZLjava/lang/Object;Ljava/lang/Object;)V")
  }
  Fingerprint(definingClass="Lr281;",name="m",returnType="V",parameters=listOf("Lnv90;","Ljava/lang/String;","Le240;","I","Lwbt0;","Ljava/lang/Integer;","I")).method.apply {
   addInstructions(0,"invoke-static/range {p0 .. p1}, Lapp/template/extension/BridgeBootstrap;->insert(Ljava/lang/Object;Ljava/lang/String;)V")
  }
  Fingerprint(definingClass="Lzrh0;",name="invoke",returnType="Ljava/lang/Object;",parameters=emptyList()).method.apply {
   addInstructions(0,"""
    invoke-static/range {p0 .. p0}, Lapp/template/extension/BridgeBootstrap;->handleSettingsClick(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :original
    sget-object v0, Lq111;->a:Lq111;
    return-object v0
   """,ExternalLabel("original",getInstruction(0)))
  }
  Fingerprint(definingClass="Lbjt0;",name="L",returnType="V",parameters=listOf("Lwbt0;")).method.apply {
   addInstructions(0,"""
    invoke-static/range {p1 .. p1}, Lapp/template/extension/BridgeBootstrap;->handle(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :original
    return-void
   """,ExternalLabel("original",getInstruction(0)))
  }
 }
}

