package app.template.patches.chatgpt

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import org.w3c.dom.Element

@Suppress("unused")
val prepareXray = patch(
    name = "Prepare Xray (inactive prototype)",
    description = "INACTIVE OFFLINE PROTOTYPE: embeds libXray and removes INTERNET permission. Xray and app networking cannot work.",
    default = false,
) {
    compatibleWith(target)
    dependsOn(removeMicrophone)
    extendWith("extensions/extension.mpe")
    execute {
        for (abi in listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")) {
            val out = resourceFile("lib/$abi/libgojni.so")
            if (out.exists()) throw PatchException("Existing libgojni.so for $abi: refusing to overwrite")
            val stream = object {}.javaClass.getResourceAsStream("/xray/$abi/libgojni.so")
                ?: throw PatchException("Missing libXray for $abi")
            out.parentFile?.mkdirs()
            stream.use { input -> out.outputStream().use { output -> input.copyTo(output) } }
        }
        document("AndroidManifest.xml").use { doc ->
            // Do not ship a partially integrated proxy that silently allows direct
            // app networking. This also prevents Xray from connecting: the process
            // shares the app's UID. Replace only after a real fail-closed design.
            var internetRemoved = false
            for (tag in listOf("uses-permission", "uses-permission-sdk-23")) {
                val permissions = doc.getElementsByTagName(tag)
                for (i in permissions.length - 1 downTo 0) {
                    val node = permissions.item(i) as Element
                    if (node.getAttribute("android:name") == "android.permission.INTERNET") {
                        node.parentNode.removeChild(node)
                        internetRemoved = true
                    }
                }
            }
            if (!internetRemoved) throw PatchException("Expected INTERNET permission missing")
            val app = doc.getElementsByTagName("application").item(0) as Element
            // Morphe 2.8.x can compress newly added native libraries. Extraction
            // allows Android to load them; uncompressed packaging can replace this
            // when the patcher version is pinned and verified.
            app.setAttribute("android:extractNativeLibs", "true")
            val services = doc.getElementsByTagName("service")
            for (i in 0 until services.length) {
                if ((services.item(i) as Element).getAttribute("android:name") == "app.template.extension.XrayService")
                    throw PatchException("Xray service already exists")
            }
            val service = doc.createElement("service")
            service.setAttribute("android:name", "app.template.extension.XrayService")
            service.setAttribute("android:exported", "false")
            service.setAttribute("android:process", ":xray")
            app.appendChild(service)
        }
    }
}
