package com.example.tacnalaptop_servicios_web

import android.content.Context
import java.text.Normalizer
import java.util.Locale
import org.json.JSONObject

object PcCompatibilityBrain {
    private var rules: JSONObject? = null

    fun initialize(context: Context) {
        if (rules != null) return
        try {
            context.assets.open("data/pc_compatibility_rules.json").bufferedReader().use {
                rules = JSONObject(it.readText())
            }
        } catch (_: Exception) {
            rules = null
        }
    }

    data class Profile(
        val socket: String? = null,
        val ramType: String? = null,
        val maxRamSlots: Int = 4,
        val maxM2Slots: Int? = null,
        val formFactor: String? = null,
        val gpuLengthMm: Int? = null,
        val gpuFanCount: Int? = null,
        val caseMaxGpuLengthMm: Int? = null,
        val coolerRadiatorMm: Int? = null,
        val caseMaxRadiatorMm: Int? = null,
        val coolerHeightMm: Int? = null,
        val caseMaxCoolerHeightMm: Int? = null,
        val highTdp: Boolean = false,
        val hasIntegratedGraphics: Boolean? = null,
        val estimatedWatts: Int? = null,
        val powerCapacity: Int? = null,
        val psuGold: Boolean? = null,
        val psuHas16Pin: Boolean? = null,
        val gpuRequires16Pin: Boolean = false,
        val gpuRequiresGold: Boolean = false,
        val isHdd: Boolean = false,
        val isSsd: Boolean = false
    )

    enum class Severity { REQUIRED, ADVISORY, OK }

    data class Advice(
        val severity: Severity,
        val message: String,
        val slot: String? = null
    )

    fun slotForProduct(product: Product): String? {
        val category = normalizeText(product.categoria.orEmpty())
        val identity = normalizeText(
            listOfNotNull(product.nombre, product.modelo).joinToString(" ")
        )
        val name = normalizeText(
            listOfNotNull(product.nombre, product.marca, product.modelo, product.descripcion)
                .joinToString(" ")
        )
        val isAntryxFxPsu = name.matchesAny(
            "\\bantryx\\b.*\\bfx\\s*[- ]?\\s*650(?:\\s*w)?\\b",
            "\\bfx\\s*[- ]?\\s*650\\s*w\\b.*\\bantryx\\b"
        )
        if (isAntryxFxPsu) return "psu"
        if (category.isNotBlank()) {
            return when {
                category.contains("fuente") ||
                    category == "psu" -> "psu"
                category.contains("cooler") || category.contains("ventilador") ||
                    category.contains("refrigeracion") || category.contains("enfriamiento") -> "cooler"
                category.contains("case") || category.contains("gabinete") -> "case"
                category.contains("placa") && category.contains("madre") ||
                    category.contains("motherboard") || category.contains("mainboard") -> "placa"
                category.contains("procesador") || category == "cpu" ->
                    if (isCoolerProduct(identity)) "cooler" else "cpu"
                category.contains("memoria") && category.contains("ram") || category == "ram" ->
                    "ram"
                category.contains("tarjeta") &&
                    (category.contains("video") || category.contains("grafica")) ||
                    category == "gpu" -> "gpu"
                category.contains("ssd") || category.contains("almacenamiento") ||
                    category.contains("disco") -> "ssd"
                else -> null
            }
        }

        return when {
            name.matchesAny(
                "\\b(?:gabinete|cases?|masterbox|vidrio\\s+templado|tempered\\s+glass)\\b"
            ) -> "case"
            isCoolerProduct(identity) -> "cooler"
            identity.matchesAny(
                "\\b(?:tarjeta\\s+de\\s+video|tarjeta\\s+grafica|gpu|rtx\\s*\\d{4}|gtx\\s*\\d{4}|rx\\s*\\d{4})\\b"
            ) -> "gpu"
            identity.matchesAny("\\b(?:placa\\s+(?:madre|base)|motherboard|mainboard|mobo)\\b") ->
                "placa"
            identity.matchesAny("\\b(?:memoria\\s+ram|ram|ddr[45])\\b") -> "ram"
            identity.matchesAny("\\b(?:ssd|nvme|hdd|disco\\s+duro|disco\\s+solido|almacenamiento)\\b") ->
                "ssd"
            name.matchesAny("\\b(?:fuente\\s+de\\s+poder|psu|power\\s+supply)\\b") -> "psu"
            identity.matchesAny(
                "\\b(?:procesador|cpu|ryzen\\s*[3579]?|core\\s*i[3579]|core\\s+ultra|xeon|threadripper)\\b"
            ) -> "cpu"
            else -> null
        }
    }

    fun isCoolerIdentity(product: Product): Boolean {
        val identity = normalizeText(
            listOfNotNull(product.nombre, product.modelo).joinToString(" ")
        )
        return isCoolerProduct(identity)
    }

    fun isOemProcessor(cpu: Product?): Boolean {
        if (cpu == null) return false
        val text = cpu.searchText()
        if (text.matchesAny(
                "(?<![a-z0-9])(?:oem|tray)(?![a-z0-9])",
                "\\bsin\\s*(?:cooler|disipador)\\b",
                "\\bno\\s*(?:incluye|incluido)\\s*(?:cooler|disipador)\\b"
            )
        ) return true

        val coolerRules = rules?.optJSONObject("cooling_tiers")
            ?.optJSONObject("cooler_incluido")
            ?.optJSONArray("no_incluye")
            ?: return false
        return (0 until coolerRules.length()).any { index ->
            val pattern = coolerRules.optJSONObject(index)?.optString("patron").orEmpty()
            pattern.isNotBlank() && Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(text)
        }
    }

    private fun isCoolerProduct(name: String): Boolean {
        val withoutBrandName = name.replace(Regex("\\bcooler\\s+master\\b"), " ")
        return withoutBrandName.matchesAny(
            "\\b(?:cpu\\s+cooler|cooler\\s+(?:para|de)\\s+cpu|disipador|ventiladores?|fans?|peerless|ak\\s*\\d{3}|hyper\\s*212|nh-[a-z]\\d{1,2}|assassin|aio|radiador|liquid[ao]?|refrigeracion\\s+liquida|water\\s+cooling|heat\\s*pipes?)\\b",
            "\\b(?:120|240|360)\\s*mm\\b"
        )
    }

    fun profile(product: Product): Profile {
        val text = product.searchText()
        val category = product.categoria.orEmpty().normalized()
        val socket = when {
            text.matchesAny("core\\s*ultra\\s*[2579]?\\s*2\\d\\d", "\\bb860\\b", "\\bz890\\b") ->
                "LGA1851"
            text.matchesAny("\\b(?:h610|b660|b760|z690|z790)\\w*\\b") ||
                text.containsCoreGeneration(12, 14) -> "LGA1700"
            text.matchesAny("\\bcore\\s*i[3579]\\s*[- ]?1[01]\\d{2,3}[a-z]{0,3}\\b") ->
                "LGA1200"
            text.matchesAny("\\b(?:a320|b350|x370|b450|x470|a520|b550|x570)\\w*\\b") ||
                text.matchesAny("\\bryzen\\s*[3579]?\\s*[1-5]\\d{3}(?:gt|g|x3d|x)?\\b") -> "AM4"
            text.matchesAny("\\b(?:a620|b650|x670|b840|b850|x870)\\w*\\b") ||
                text.matchesAny("\\bryzen\\s*[3579]?\\s*[789]\\d{3}(?:gt|g|x3d|x)?\\b") -> "AM5"
            else -> null
        }
        val isCpu = category.contains("procesador") || text.matchesAny(
            "\\bryzen\\b", "\\bcore\\s*i[3579]\\b", "\\bcore\\s*ultra\\b",
            "\\bxeon\\b", "\\bthreadripper\\b", "\\bcpu\\b"
        )
        val isIntel = text.matchesAny("\\bcore\\s*i[3579]\\b", "\\bcore\\s*ultra\\b", "\\bxeon\\b")
        val isRyzen = text.contains("ryzen")
        val isGpu = category.contains("gpu") || category.contains("tarjeta de video") ||
            category.contains("tarjeta grafica") ||
            text.matchesAny("\\brtx\\s*\\d{4}\\b", "\\bgtx\\s*\\d{4}\\b", "\\brx\\s*\\d{4}\\b")
        val highTdp = isCpu && text.matchesAny(
            "\\bryzen\\s*[79]\\s*[1-9]\\d{3}",
            "\\bcore\\s*i[79]\\s*[- ]?\\d{4,5}",
            "\\bcore\\s*ultra\\s*[79]\\s*[- ]?\\d{3}",
            "\\bcore\\s*i[3579]\\s*[- ]?\\d{4,5}\\s*(?:k|kf|ks)\\b",
            "\\bryzen\\s*[3579]?\\s*[1-9]\\d{3}\\s*(?:x3d|x)\\b",
            "(?<![0-9.,])[5-9](?:[.,]\\d{1,2})?\\s*ghz\\b"
        )
        val integrated = when {
            !isCpu -> null
            text.matchesAny(
                "\\b(?:core\\s*)?i[3579]\\s*[- ]?\\d{4,5}\\s*(?:kf|ks|f)\\b",
                "\\b(?:core\\s*)?ultra\\s*[579]\\s*2\\d{2}\\s*(?:kf|ks|f)\\b",
                "\\bxeon\\b",
                "\\bthreadripper\\b"
            ) -> false
            isRyzen && text.matchesAny(
                "\\bryzen\\s*[3579]\\s*(?:pro\\s*)?\\d{4}(?:g|gt|ge)\\b"
            ) -> true
            isRyzen && text.matchesAny(
                "\\bryzen\\s*[3579]\\s*(?:pro\\s*)?[579]\\d{3}(?:x3d|xt|x|f)?(?![a-z0-9])"
            ) -> false
            isIntel -> true
            else -> null
        }
        val explicitWatts = text.findInt("\\b(\\d{2,4})\\s?w\\b")
        val estimatedWatts = when {
            isGpu -> gpuWatts(text)
            !isCpu -> null
            explicitWatts != null -> explicitWatts
            else -> cpuWatts(text, highTdp)
        }
        val ramType = when {
            text.contains("ddr5") -> "DDR5"
            text.contains("ddr4") -> "DDR4"
            else -> null
        }
        val formFactor = detectFormFactor(text, category)
        val explicitRamSlots = text.findInt("\\b([1-8])\\s*(?:x\\s*)?(?:ranuras?|slots?|dimm)\\b")
        val compactBoard = text.matchesAny(
            "(?<![a-z0-9])(?:a520m|h610m|a320m|b450m[\\s_-]*a|b650m[\\s_-]*h)(?![a-z0-9])"
        )
        val maxRamSlots = explicitRamSlots ?: if (compactBoard) 2 else 4
        val isMotherboard = category.contains("placa") || text.matchesAny(
            "\\b(?:placa\\s*(?:madre|base)|motherboard|mainboard|mobo)\\b"
        ) || socket != null && !isCpu
        val maxM2Slots = text.findInt(
            "\\b([1-6])\\s*(?:x\\s*)?(?:puertos?|slots?|ranuras?)?\\s*(?:m\\.?2|nvme)\\b",
            "\\b(?:m\\.?2|nvme)\\s*(?:slots?|ranuras?)?\\s*(?:x\\s*)?([1-6])\\b"
        ) ?: chipsetM2Slots(text) ?: when (formFactor) {
            "Mini-ITX", "Micro-ATX" -> 2
            "ATX" -> 3
            else -> null
        }
        val powerCapacity = if (category.contains("fuente") || text.contains("psu") ||
            text.contains("power supply") || text.contains("fuente")
        ) text.findInt("\\b(\\d{3,4})\\s*(?:w|watts?|vatios?)\\b") else null
        val isPsu = powerCapacity != null || category.contains("fuente") || text.contains("psu")
        val gpuRequires16Pin = isGpu && text.matchesAny(
            "\\b(?:12v.?hpwr|12\\s*\\+\\s*4\\s*[- ]?pin|16\\s*[- ]?pin)\\b"
        )
        val gpuRequiresGold = isGpu && text.matchesAny(
            "\\b(?:requires?|requiere|recommended|recomendad[oa]s?)\\D{0,24}80\\s*(?:plus|\\+)\\s*gold\\b"
        )
        val isCase = category.contains("case") || category.contains("gabinete") ||
            text.matchesAny("\\bcase\\b", "\\bgabinete\\b")
        val isCooler = category.contains("cooler") || category.contains("refrigeracion") ||
            text.matchesAny("\\b(?:aio|cooler|disipador|radiador)\\b")
        val isStorage = category.contains("almacenamiento") ||
            text.matchesAny("\\b(?:ssd|nvme|hdd|disco\\s*duro|disco\\s*solido)\\b")
        return Profile(
            socket = socket,
            ramType = ramType,
            maxRamSlots = maxRamSlots,
            maxM2Slots = if (isMotherboard) maxM2Slots else null,
            formFactor = if (category.contains("placa") || isCase) formFactor else null,
            gpuLengthMm = if (isGpu) text.findInt(
                "\\b(?:largo|longitud|length)\\s*[:=]?\\s*(\\d{3})\\s*mm\\b",
                "\\bgpu\\s*(?:length|largo)\\s*[:=]?\\s*(\\d{3})\\s*mm\\b"
            ) else null,
            gpuFanCount = if (isGpu) when {
                text.matchesAny("\\b(?:3|triple)[\\s-]*(?:fan|ventiladores?)\\b") -> 3
                text.matchesAny("\\b(?:2|dual)[\\s-]*(?:fan|ventiladores?)\\b") -> 2
                else -> null
            } else null,
            caseMaxGpuLengthMm = if (isCase) text.findInt(
                "\\b(?:max(?:imo)?\\s*(?:gpu|tarjeta\\s*grafica)|(?:gpu|tarjeta\\s*grafica)\\s*max(?:imo)?)\\s*[:=]?\\s*(\\d{3})\\s*mm\\b"
            ) else null,
            coolerRadiatorMm = if (isCooler) text.findInt(
                "\\b(?:aio|radiador|radiator|refrigeracion\\s*liquida)\\D{0,16}(120|240|360)\\s*mm\\b",
                "\\b(120|240|360)\\s*mm\\D{0,16}(?:aio|radiador|radiator)\\b"
            ) else null,
            caseMaxRadiatorMm = if (isCase) text.findInt(
                "\\b(?:max(?:imo)?\\s*(?:radiador|radiator)|(?:radiador|radiator)\\s*max(?:imo)?)\\s*[:=]?\\s*(120|240|360)\\s*mm\\b"
            ) else null,
            coolerHeightMm = if (isCooler) text.findInt(
                "\\b(?:alto|altura|height)\\s*[:=]?\\s*(\\d{2,3})\\s*mm\\b"
            ) else null,
            caseMaxCoolerHeightMm = if (isCase) text.findInt(
                "\\b(?:max(?:imo)?\\s*(?:cooler|disipador)|(?:cooler|disipador)\\s*max(?:imo)?)\\s*[:=]?\\s*(\\d{2,3})\\s*mm\\b"
            ) else null,
            highTdp = highTdp,
            hasIntegratedGraphics = integrated,
            estimatedWatts = estimatedWatts,
            powerCapacity = powerCapacity,
            psuGold = if (isPsu) when {
                text.matchesAny("\\b80\\s*(?:plus|\\+)\\s*gold\\b") -> true
                text.matchesAny("\\b80\\s*(?:plus|\\+)\\s*(?:white|standard|bronze)\\b", "\\bbronze\\b") -> false
                else -> null
            } else null,
            psuHas16Pin = if (isPsu) text.matchesAny(
                "\\b(?:12v.?hpwr|12\\s*\\+\\s*4\\s*[- ]?pin|16\\s*[- ]?pin)\\b"
            ) else null,
            gpuRequires16Pin = gpuRequires16Pin,
            gpuRequiresGold = gpuRequiresGold,
            isHdd = isStorage && text.matchesAny("\\b(?:hdd|disco\\s*duro|hard\\s*disk\\s*drive)\\b"),
            isSsd = isStorage && text.matchesAny(
                "\\b(?:ssd|nvme|m\\.?2|solid\\s*state\\s*drive|disco\\s*solido)\\b"
            )
        )
    }

    fun compatible(cpu: Product?, board: Product?, memory: Product? = null): Boolean {
        val cpuProfile = cpu?.let(::profile)
        val boardProfile = board?.let(::profile)
        val memoryProfile = memory?.let(::profile)
        if (cpuProfile?.socket != null && boardProfile?.socket != null &&
            cpuProfile.socket != boardProfile.socket
        ) return false
        if (boardProfile?.ramType != null && memoryProfile?.ramType != null &&
            boardProfile.ramType != memoryProfile.ramType
        ) return false
        return true
    }

    fun compatibleFormFactor(board: Product, case: Product): Boolean {
        val boardFormat = profile(board).formFactor ?: return true
        val caseFormat = profile(case).formFactor ?: return true
        return caseSupports(caseFormat, boardFormat)
    }

    fun compatibleGpuClearance(gpu: Product, case: Product): Boolean {
        val gpuProfile = profile(gpu)
        val caseProfile = profile(case)
        return gpuProfile.gpuLengthMm == null ||
            caseProfile.caseMaxGpuLengthMm == null ||
            gpuProfile.gpuLengthMm <= caseProfile.caseMaxGpuLengthMm
    }

    fun compatibleStorageCapacity(board: Product, quantity: Int = 1, drive: Product): Boolean {
        val boardProfile = profile(board)
        val driveProfile = profile(drive)
        val nvme = driveProfile.isSsd &&
            normalizeText("${drive.nombre} ${drive.modelo.orEmpty()}").matchesAny(
                "\\b(?:nvme|m\\.?2|pcie|pci e|gen\\s*[345])\\b"
            )
        val max = boardProfile.maxM2Slots ?: return true
        return !nvme || quantity <= max
    }

    fun modelVariant(category: String, product: Product): Pair<String, String>? {
        val root = rules?.optJSONObject("modelos_3d") ?: return null
        val entries = root.optJSONArray(category) ?: return null
        val text = normalizeText(
            "${product.modelo.orEmpty()} ${product.nombre} ${product.marca.orEmpty()}"
        )
        for (index in 0 until entries.length()) {
            val entry = entries.optJSONObject(index) ?: continue
            val pattern = entry.optString("patron")
            if (pattern.isNotBlank() &&
                Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(text)
            ) {
                return entry.optString("variante") to entry.optString("archivo")
            }
        }
        return null
}

    fun normalizeText(text: String): String =
        Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[™®©]"), " ")
            .replace(Regex("[\\-_/,;:()\\[\\]\"']"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun advice(
        selected: Map<String, Product>,
        quantities: Map<String, Int>,
        multiSelections: Map<String, List<Product>> = emptyMap()
    ): List<Advice> {
        val result = mutableListOf<Advice>()
        listOf(
            "placa" to "Falta seleccionar una placa madre.",
            "cpu" to "Falta seleccionar un procesador.",
            "ram" to "Falta seleccionar memoria RAM.",
            "ssd" to "Falta seleccionar almacenamiento.",
            "psu" to "Falta seleccionar una fuente de poder.",
            "case" to "Falta seleccionar un gabinete."
        ).forEach { (slot, message) ->
            if (selected[slot] == null) result += Advice(Severity.REQUIRED, message, slot)
        }

        val cpu = selected["cpu"]
        val board = selected["placa"]
        val memory = selected["ram"]
        if (cpu != null && isOemProcessor(cpu) && selected["cooler"] == null) {
            result += Advice(
                Severity.REQUIRED,
                "El procesador ${cpu.nombre} es versión OEM y requiere agregar un cooler compatible.",
                "cooler"
            )
        }
        if (!compatible(cpu, board)) {
            result += Advice(Severity.REQUIRED, "El socket del procesador no coincide con la placa madre.", "cpu")
        }
        val boardProfile = board?.let(::profile)
        val memoryProfile = memory?.let(::profile)
        if (boardProfile?.ramType != null && memoryProfile?.ramType != null &&
            boardProfile.ramType != memoryProfile.ramType
        ) {
            result += Advice(Severity.REQUIRED, "La memoria seleccionada no coincide con el tipo admitido por la placa.", "ram")
        }

        val ramUnits = multiSelections["ram"].orEmpty()
        val ramQty = if (ramUnits.isNotEmpty()) ramUnits.size else memory?.let { product ->
            product.searchText().findInt("\\b([1-8])\\s*x\\s*\\d{1,3}\\s*gb\\b") ?: 1
        }?.times(quantities["ram"] ?: 1) ?: 0
        if (memory != null && boardProfile != null && ramQty > boardProfile.maxRamSlots) {
            result += Advice(Severity.REQUIRED, "La cantidad de módulos supera las ranuras de memoria de la placa.", "ram")
        }
        if (memory != null && ramQty < 2) {
            result += Advice(Severity.ADVISORY, "Considera usar 2 módulos compatibles para aprovechar Dual Channel.", "ram")
        }
        if (cpu?.let(::profile)?.highTdp == true &&
            selected["cooler"]?.let { product ->
                val coolerName = "${product.nombre} ${product.modelo.orEmpty()}".lowercase()
                "líquida" in coolerName || "liquida" in coolerName || "torre" in coolerName
            } != true
        ) {
            result += Advice(Severity.ADVISORY, "Un cooler de torre o líquido puede ayudar con este procesador de alto TDP.", "cooler")
        }
        if (cpu?.let(::profile)?.hasIntegratedGraphics == false && selected["gpu"] == null) {
            result += Advice(
                Severity.REQUIRED,
                "Este procesador no tiene gráficos integrados. Sin una tarjeta gráfica dedicada, el equipo no dará salida de video.",
                "gpu"
            )
        }
        val gpu = selected["gpu"]
        val gpuProfile = gpu?.let(::profile)
        val caseProfile = selected["case"]?.let(::profile)
        val coolerProfile = selected["cooler"]?.let(::profile)
        val moboFormFactor = boardProfile?.formFactor
        val caseFormFactor = caseProfile?.formFactor
        if (moboFormFactor != null && caseFormFactor != null &&
            !caseSupports(caseFormFactor, moboFormFactor)
        ) {
            result += Advice(
                Severity.REQUIRED,
                "El formato $moboFormFactor de la placa puede no caber en el gabinete $caseFormFactor. Verifica las dimensiones.",
                "case"
            )
        }
        if (gpuProfile?.gpuLengthMm != null && caseProfile?.caseMaxGpuLengthMm != null &&
            gpuProfile.gpuLengthMm > caseProfile.caseMaxGpuLengthMm
        ) {
            result += Advice(
                Severity.REQUIRED,
                "La tarjeta gráfica mide ${gpuProfile.gpuLengthMm} mm y supera el espacio máximo de ${caseProfile.caseMaxGpuLengthMm} mm del gabinete.",
                "gpu"
            )
        }
        if (coolerProfile?.coolerRadiatorMm != null && caseProfile?.caseMaxRadiatorMm != null &&
            coolerProfile.coolerRadiatorMm > caseProfile.caseMaxRadiatorMm ||
            coolerProfile?.coolerHeightMm != null && caseProfile?.caseMaxCoolerHeightMm != null &&
            coolerProfile.coolerHeightMm > caseProfile.caseMaxCoolerHeightMm
        ) {
            result += Advice(
                Severity.REQUIRED,
                "El cooler o radiador puede exceder el espacio disponible en el gabinete. Verifica las medidas.",
                "cooler"
            )
        }
        val storage = selected["ssd"]
        val storageUnits = multiSelections["ssd"].orEmpty()
        val storageProfile = storage?.let(::profile)
        val m2Count = if (storageUnits.isNotEmpty()) {
            storageUnits.count { unit ->
                profile(unit).isSsd &&
                    unit.searchText().matchesAny("\\b(?:nvme|m\\.?2)\\b")
            }
        } else if (storageProfile?.isSsd == true &&
            storage.searchText().matchesAny("\\b(?:nvme|m\\.?2)\\b")
        ) quantities["ssd"] ?: 1 else 0
        if (m2Count > (boardProfile?.maxM2Slots ?: Int.MAX_VALUE)) {
            result += Advice(
                Severity.REQUIRED,
                "La cantidad de unidades NVMe M.2 supera los puertos estimados de la placa madre.",
                "ssd"
            )
        }
        val hasHddOnly = if (storageUnits.isNotEmpty()) {
            storageUnits.any { profile(it).isHdd } &&
                storageUnits.none { profile(it).isSsd }
        } else storageProfile?.isHdd == true && storageProfile.isSsd.not()
        if (hasHddOnly) {
            result += Advice(
                Severity.ADVISORY,
                "Solo elegiste almacenamiento HDD. Agrega un SSD NVMe o SATA para el sistema operativo.",
                "ssd"
            )
        }
        val powerSupply = selected["psu"]
        val powerProfile = powerSupply?.let(::profile)
        val cpuWatts = cpu?.let(::profile)?.estimatedWatts ?: if (cpu != null) 95 else 0
        val gpuWatts = gpuProfile?.estimatedWatts ?: 0
        val estimatedLoad = if (cpu != null || gpu != null) cpuWatts + gpuWatts + 100 else null
        if (powerSupply != null && powerProfile?.powerCapacity != null &&
            estimatedLoad != null && powerProfile.powerCapacity < kotlin.math.ceil(estimatedLoad * 1.25).toInt()
        ) {
            result += Advice(
                Severity.REQUIRED,
                "La fuente puede ser insuficiente: considera al menos ${kotlin.math.ceil((estimatedLoad ?: 0) * 1.25).toInt()} W incluyendo 25% de margen.",
                "psu"
            )
        } else if (powerSupply != null && powerProfile?.powerCapacity == null) {
            result += Advice(Severity.ADVISORY, "Verifica los watts de la fuente y deja un margen aproximado del 25%.", "psu")
        }
        if (gpuProfile?.gpuRequires16Pin == true && powerProfile?.psuHas16Pin != true) {
            result += Advice(
                Severity.ADVISORY,
                "La GPU requiere 12VHPWR/16-pin y no se detecta ese conector en la fuente. Verifica el conector nativo o un adaptador aprobado.",
                "psu"
            )
        }
        if ((gpuProfile?.gpuRequiresGold == true || gpuProfile?.gpuRequires16Pin == true) &&
            powerProfile?.psuGold != true
        ) {
            result += Advice(
                Severity.ADVISORY,
                "Para esta GPU de alto consumo, considera una fuente 80 Plus Gold con potencia y conectores adecuados.",
                "psu"
            )
        }
        if (estimatedLoad != null) {
            val recommendedBackupWatts = kotlin.math.ceil(estimatedLoad * 1.25).toInt()
            result += Advice(
                Severity.ADVISORY,
                if (estimatedLoad >= 450) {
                    "El consumo estimado es $estimatedLoad W. Considera un UPS con salida de al menos $recommendedBackupWatts W."
                } else {
                    "Considera un UPS o estabilizador dimensionado para el consumo estimado de $estimatedLoad W."
                },
                "psu"
            )
        }
        if (result.isEmpty()) result += Advice(Severity.OK, "La selección básica no presenta conflictos detectados.")
        return result
    }

    private fun String.matchesAny(vararg patterns: String): Boolean =
        patterns.any { Regex(it, RegexOption.IGNORE_CASE).containsMatchIn(this) }

    private fun Product.searchText(): String =
        listOfNotNull(nombre, marca, modelo, descripcion, categoria)
            .joinToString(" ")
            .normalized()

    private fun String.normalized(): String =
        Normalizer.normalize(this, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace('×', 'x')
            .replace(Regex("\\s+"), " ")
            .lowercase(Locale.ROOT)

    private fun String.findInt(vararg patterns: String): Int? =
        patterns.firstNotNullOfOrNull { pattern ->
            Regex(pattern, RegexOption.IGNORE_CASE).find(this)?.groupValues?.drop(1)
                ?.firstOrNull(String::isNotBlank)?.toIntOrNull()
        }

    private fun String.containsCoreGeneration(min: Int, max: Int): Boolean {
        val generation = Regex("\\bcore\\s*i[3579]\\s*[- ]?(\\d{2})\\d{2,3}[a-z]{0,3}\\b")
            .find(this)?.groupValues?.getOrNull(1)?.toIntOrNull()
        return generation != null && generation in min..max
    }

    private fun detectFormFactor(text: String, category: String): String? {
        val isMobo = category.contains("placa") || text.matchesAny("\\bmobo\\b", "\\bmotherboard\\b")
        return when {
            text.matchesAny("\\b(?:mini[\\s-]*itx|m-?itx)\\b") ||
                isMobo && text.matchesAny(
                    "(?<![a-z0-9])(?:a320|b350|x370|b450|x470|a520|b550|x570|a620|b650|x670|b840|b850|x870|h410|b460|h470|h510|b560|z490|z590|h610|b660|h670|b760|z690|z790|h810|b860|h870|z890)i(?![a-z0-9])"
                ) -> "Mini-ITX"
            text.matchesAny("\\b(?:micro[\\s-]*atx|m-?atx|u-?atx)\\b") ||
                isMobo && text.matchesAny("(?<![a-z0-9])[abhxz]\\d{3}[a-z]?m(?![a-z0-9])") ->
                "Micro-ATX"
            text.matchesAny("\\b(?:full|mid)[\\s-]*tower\\b", "\\b(?:full|mid)[\\s-]*atx\\b") ->
                "ATX"
            text.matchesAny("(?<![a-z0-9])atx(?![a-z0-9])") -> "ATX"
            else -> null
        }
    }

    private fun chipsetM2Slots(text: String): Int? = when {
        text.matchesAny("(?<![a-z0-9])(?:a320|a520|h410|h510|h610)[a-z]?(?![0-9])") -> 1
        text.matchesAny("(?<![a-z0-9])(?:b350|b450|b550|b460|b560|b660|b760|a620|b650|b840|b850)[a-z]?(?![0-9])") -> 2
        text.matchesAny("(?<![a-z0-9])(?:x370|x470|x570|z490|z590|x670|x870|z690|z790|z890)[a-z]?(?![0-9])") -> 3
        else -> null
    }

    private fun caseSupports(caseFormat: String, boardFormat: String): Boolean =
        when (caseFormat) {
            "ATX" -> boardFormat in setOf("ATX", "Micro-ATX", "Mini-ITX")
            "Micro-ATX" -> boardFormat in setOf("Micro-ATX", "Mini-ITX")
            "Mini-ITX" -> boardFormat == "Mini-ITX"
            else -> true
        }

    private fun gpuWatts(text: String): Int = when {
        text.matchesAny("\\brtx\\s*4090\\b") -> 450
        text.matchesAny("\\brtx\\s*4080\\b") -> 320
        text.matchesAny("\\brtx\\s*4070\\b") -> 200
        text.matchesAny("\\brtx\\s*3060\\b") -> 170
        text.matchesAny("\\brtx\\s*4060\\b") -> 115
        text.matchesAny("\\brx\\s*7600\\b") -> 165
        text.matchesAny("\\brx\\s*6600\\b") -> 132
        isGpuFallback(text) -> 180
        else -> 0
    }

    private fun cpuWatts(text: String, highTdp: Boolean): Int = when {
        text.matchesAny("\\bryzen\\s*9\\b", "\\bcore\\s*i9\\b", "\\bcore\\s*ultra\\s*9\\b") -> 200
        text.matchesAny("\\bryzen\\s*7\\b", "\\bcore\\s*i7\\b", "\\bcore\\s*ultra\\s*7\\b") -> 140
        text.matchesAny("\\bryzen\\s*5\\b", "\\bcore\\s*i5\\b", "\\bcore\\s*ultra\\s*5\\b") -> 105
        text.matchesAny(
            "\\bryzen\\s*3\\b",
            "\\bcore\\s*i3\\b",
            "\\bathlon\\b",
            "\\bpentium\\b",
            "\\bceleron\\b"
        ) -> 65
        highTdp -> 125
        else -> 95
    }

    private fun isGpuFallback(text: String): Boolean =
        text.matchesAny("\\brtx\\s*\\d{4}\\b", "\\bgtx\\s*\\d{4}\\b", "\\brx\\s*\\d{4}\\b")

}
