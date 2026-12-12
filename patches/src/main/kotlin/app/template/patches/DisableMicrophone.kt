package app.template.patches.chatgpt

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.SupportedAbi
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import org.w3c.dom.Element

internal val target = Compatibility(
    name = "ChatGPT",
    packageName = "com.openai.chatgpt",
    apkFileType = ApkFileType.APKM,
    appIconColor = 0x10A37F,
    targets = listOf(AppTarget(version = "1.2026.293", isExperimental = true, versionCodes = mapOf(SupportedAbi.ARM64_V8A to 2629310, SupportedAbi.ARMEABI_V7A to 2629310, SupportedAbi.X86 to 2629310, SupportedAbi.X86_64 to 2629310))),
)

@Suppress("unused")
val removeMicrophone = patch(
    name = "Disable microphone (experimental)",
    description = "Removes microphone permissions. Voice UI and network paths may remain; camera is retained.",
    default = false,
) {
    compatibleWith(target)
    execute {
        document("AndroidManifest.xml").use { doc ->
            val permissions = setOf("android.permission.RECORD_AUDIO", "android.permission.FOREGROUND_SERVICE_MICROPHONE")
            var removedAudio = false
            listOf("uses-permission", "uses-permission-sdk-23").forEach { tag ->
                val nodes = doc.getElementsByTagName(tag)
                for (i in nodes.length - 1 downTo 0) {
                    val node = nodes.item(i) as Element
                    val name = node.getAttribute("android:name")
                    if (name in permissions) {
                        if (name == "android.permission.RECORD_AUDIO") removedAudio = true
                        node.parentNode.removeChild(node)
                    }
                }
            }
            if (!removedAudio) throw PatchException("Expected RECORD_AUDIO permission not found")
        }
    }
}

