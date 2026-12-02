package com.example.tacnalaptop_servicios_web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PcCompatibilityBrainTest {
    @Test
    fun detectsAmdSocketGraphicsAndIntelGeneration() {
        val ryzenG = product("AMD Ryzen 5 5600G")
        val ryzen = product("AMD Ryzen 5 5600")
        val intel = product("Intel Core i7-14700K")

        assertEquals("AM4", PcCompatibilityBrain.profile(ryzenG).socket)
        assertEquals(true, PcCompatibilityBrain.profile(ryzenG).hasIntegratedGraphics)
        assertEquals(false, PcCompatibilityBrain.profile(ryzen).hasIntegratedGraphics)
        assertEquals("LGA1700", PcCompatibilityBrain.profile(intel).socket)
        assertTrue(PcCompatibilityBrain.profile(intel).highTdp)
    }

    @Test
    fun detectsNoIntegratedGraphicsOnIntelFAndRejectsSocketMismatch() {
        val cpu = product("Intel Core i5-12400F")
        val board = product("Placa madre AMD B550 DDR4")

        assertEquals("LGA1700", PcCompatibilityBrain.profile(cpu).socket)
        assertEquals(false, PcCompatibilityBrain.profile(cpu).hasIntegratedGraphics)
        assertFalse(PcCompatibilityBrain.compatible(cpu, board))
    }

    @Test
    fun rejectsMemoryGenerationMismatch() {
        val board = product("Placa madre B650 DDR5")
        val memory = product("Memoria RAM DDR4 3200 MHz")

        assertFalse(PcCompatibilityBrain.compatible(null, board, memory))
    }

    @Test
    fun recognizesAm5AndCompactBoardMemoryLimit() {
        val cpu = product("AMD Ryzen 7 9700X")
        val compactBoard = product("Placa madre A520M DDR4")
        val intel = product("Intel Core i9-10900K")

        assertEquals("AM5", PcCompatibilityBrain.profile(cpu).socket)
        assertEquals(2, PcCompatibilityBrain.profile(compactBoard).maxRamSlots)
        assertEquals("LGA1200", PcCompatibilityBrain.profile(intel).socket)
    }

    @Test
    fun detectsIntegratedGraphicsExceptionsAndWarnsOrangeWithoutDedicatedGpu() {
        val ryzenG = product("AMD Ryzen 5 5600G", "Procesadores")
        val intelKs = product("Intel Core i9-14900KS", "Procesadores")
        val xeon = product("Intel Xeon W-2400", "Procesadores")
        val ryzen9 = product("AMD Ryzen 9 7950X", "Procesadores")

        assertEquals(true, PcCompatibilityBrain.profile(ryzenG).hasIntegratedGraphics)
        assertEquals(false, PcCompatibilityBrain.profile(intelKs).hasIntegratedGraphics)
        assertEquals(false, PcCompatibilityBrain.profile(xeon).hasIntegratedGraphics)
        assertEquals(200, PcCompatibilityBrain.profile(ryzen9).estimatedWatts)
        assertTrue(
            PcCompatibilityBrain.advice(
                mapOf("cpu" to intelKs),
                emptyMap()
            ).any { it.severity == PcCompatibilityBrain.Severity.REQUIRED && it.slot == "gpu" }
        )
    }

    @Test
    fun flagsPhysicalClearanceAndM2CapacityLimits() {
        val board = product("Placa madre ATX B760", "Placas madre")
        val case = product("Case Micro ATX max GPU 320 mm max radiador 240 mm", "Cases")
        val gpu = product("Tarjeta de video RTX 4060 largo 340 mm", "Tarjetas de video")
        val cooler = product("AIO radiador 360 mm", "Refrigeración")
        val nvme = product("Unidad SSD NVMe M.2 1 TB", "Almacenamiento")
        val miniCase = product("Case Mini ITX", "Cases")

        assertEquals("Mini-ITX", PcCompatibilityBrain.profile(miniCase).formFactor)
        assertEquals(3, PcCompatibilityBrain.profile(gpu.copy(nombre = "GPU RTX 4060 3 ventiladores")).gpuFanCount)
        assertTrue(
            PcCompatibilityBrain.advice(
                mapOf("placa" to board, "case" to case, "gpu" to gpu, "cooler" to cooler),
                emptyMap()
            ).any { it.severity == PcCompatibilityBrain.Severity.REQUIRED && it.slot == "gpu" }
        )
        assertTrue(
            PcCompatibilityBrain.advice(
                mapOf("placa" to board, "case" to case, "gpu" to gpu, "cooler" to cooler),
                emptyMap()
            ).any { it.severity == PcCompatibilityBrain.Severity.REQUIRED && it.slot == "cooler" }
        )
        assertTrue(
            PcCompatibilityBrain.advice(
                mapOf("placa" to board, "ssd" to nvme),
                mapOf("ssd" to 4)
            ).any { it.message.contains("M.2") }
        )
    }

    @Test
    fun recommendsDualChannelHddReplacementPowerConnectorsAndBackup() {
        val cpu = product("AMD Ryzen 5 5600", "Procesadores")
        val memory = product("Memoria RAM DDR4 16 GB", "Memorias RAM")
        val hdd = product("Disco duro HDD 1 TB", "Almacenamiento")
        val gpu = product("GPU RTX 4080 12VHPWR", "Tarjetas de video")
        val bronzePsu = product("Fuente de poder 650 W 80 Plus Bronze", "Fuentes de poder")

        val issues = PcCompatibilityBrain.advice(
            mapOf("cpu" to cpu, "ram" to memory, "ssd" to hdd, "gpu" to gpu, "psu" to bronzePsu),
            mapOf("ram" to 1)
        )

        assertTrue(issues.any { it.severity == PcCompatibilityBrain.Severity.ADVISORY && it.message.contains("Dual Channel") })
        assertTrue(issues.any { it.message.contains("HDD") })
        assertTrue(issues.any { it.message.contains("12VHPWR/16-pin") })
        assertTrue(issues.any { it.message.contains("UPS") })
    }

    @Test
    fun classifiesByDatabaseCategoryAndKeepsCoolerMasterCasesOutOfCooling() {
        val cpu = product("Intel Core i5 12400F", "Procesadores")
        val motherboard = product("Placa madre B760", "Placas madre")
        val case = product("MasterBox Q300L", "Cases", brand = "Cooler Master")
        val cooler = product("Peerless Assassin 120 SE", "Procesadores")

        assertEquals("cpu", PcCompatibilityBrain.slotForProduct(cpu))
        assertEquals("placa", PcCompatibilityBrain.slotForProduct(motherboard))
        assertEquals("case", PcCompatibilityBrain.slotForProduct(case))
        assertEquals("cooler", PcCompatibilityBrain.slotForProduct(cooler))
    }

    @Test
    fun onlyUsesProductNameWhenCategoryIsMissingAndChecksCoolerBeforeCpu() {
        val cooler = product("Thermalright Peerless Assassin 120 SE", "")
        val case = product("Cooler Master MasterBox", "")
        val unknownCategory = product("AMD Ryzen 5 5600", "Periféricos")

        assertEquals("cooler", PcCompatibilityBrain.slotForProduct(cooler))
        assertEquals("case", PcCompatibilityBrain.slotForProduct(case))
        assertEquals(null, PcCompatibilityBrain.slotForProduct(unknownCategory))
    }

    @Test
    fun keepsCpuClassificationIndependentOfDescriptionAndRecognizesRealCoolers() {
        val ryzenWithIncludedCooler = product(
            "AMD Ryzen 5 5600G",
            "Procesadores (CPU)",
            description = "Incluye disipador"
        )
        val intelWithCoolerDescription = product(
            "Intel Core i5-12400F",
            "Procesadores",
            description = "Disipador compatible con el socket"
        )
        val coolerListingCompatibleCpus = product(
            "DeepCool AK400",
            "Refrigeración",
            description = "Compatible con Ryzen 5 5600G y Core i5"
        )
        val cpuWithoutCategory = product("AMD Ryzen 5 5600G", "")
        val explicitCoolerName = product(
            "Cooler Master Hyper 212",
            "Procesadores (CPU)"
        )

        assertEquals("cpu", PcCompatibilityBrain.slotForProduct(ryzenWithIncludedCooler))
        assertEquals("cpu", PcCompatibilityBrain.slotForProduct(intelWithCoolerDescription))
        assertEquals("cooler", PcCompatibilityBrain.slotForProduct(coolerListingCompatibleCpus))
        assertEquals("cpu", PcCompatibilityBrain.slotForProduct(cpuWithoutCategory))
        assertEquals("cooler", PcCompatibilityBrain.slotForProduct(explicitCoolerName))
        assertTrue(PcCompatibilityBrain.isCoolerIdentity(explicitCoolerName))
    }

    private fun product(name: String) = product(name, "")

    private fun product(
        name: String,
        category: String,
        brand: String? = null,
        description: String? = null,
        model: String? = null
    ) = Product(
        id = name,
        nombre = name,
        marca = brand,
        modelo = model,
        precio = 0.0,
        stock = null,
        descripcion = description,
        imagen = null,
        idCategoria = null,
        categoria = category
    )
}
