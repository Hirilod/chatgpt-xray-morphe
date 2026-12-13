package app.template.patches.chatgpt

import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile

val diagnosticsPatch = patch(
    name = "Xray: подробная диагностика",
    description = "Временный журнал сетевых событий и ошибок с выгрузкой в файл.",
    default = false,
) {
    compatibleWith(target)
    dependsOn(routedPreview)
    execute {
        val marker = resourceFile("assets/xray-diagnostics-enabled")
        marker.parentFile?.mkdirs()
        marker.writeText("enabled")
    }
}
