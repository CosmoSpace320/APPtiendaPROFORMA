package com.example.tacnalaptop_servicios_web

enum class BuildCheckSeverity {
    ERROR,
    WARNING,
    OK
}

data class BuildCheckIssue(
    val slot: String,
    val severity: BuildCheckSeverity,
    val message: String
)

object BuildChecker {
    private val requiredSlots = listOf(
        "placa" to "placa base",
        "cpu" to "procesador",
        "ram" to "memoria RAM",
        "psu" to "fuente de poder",
        "ssd" to "almacenamiento"
    )

    fun inspect(
        selected: Map<String, Product>,
        ramModuleCount: Int = if (selected.containsKey("ram")) 1 else 0
    ): List<BuildCheckIssue> {
        val issues = mutableListOf<BuildCheckIssue>()
        requiredSlots.forEach { (slot, label) ->
            if (!selected.containsKey(slot)) {
                issues += BuildCheckIssue(
                    slot = slot,
                    severity = BuildCheckSeverity.ERROR,
                    message = "Falta seleccionar $label."
                )
            }
        }
        if (!selected.containsKey("gpu")) {
            issues += BuildCheckIssue(
                slot = "gpu",
                severity = BuildCheckSeverity.WARNING,
                message = "Sin tarjeta gráfica dedicada; el procesador debe incluir gráficos integrados."
            )
        }
        if (ramModuleCount == 1) {
            issues += BuildCheckIssue(
                slot = "ram",
                severity = BuildCheckSeverity.WARNING,
                message = "Un módulo de RAM seleccionado; dos módulos pueden aprovechar doble canal."
            )
        }
        val cooler = selected["cooler"]
        if (cooler == null || cooler.nombre.contains("stock", ignoreCase = true)) {
            issues += BuildCheckIssue(
                slot = "cooler",
                severity = BuildCheckSeverity.WARNING,
                message = "Verifica la refrigeración del procesador; un cooler de torre puede mejorarla."
            )
        }
        if (issues.isEmpty()) {
            issues += BuildCheckIssue(
                slot = "cpu",
                severity = BuildCheckSeverity.OK,
                message = "Están seleccionados los componentes obligatorios. Verifica compatibilidad con el fabricante."
            )
        }
        return issues
    }
}
