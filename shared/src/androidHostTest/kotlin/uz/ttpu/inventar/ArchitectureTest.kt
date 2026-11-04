package uz.ttpu.inventar

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Guards the Clean Architecture layer rules (docs/architecture.md) on every test run:
 *
 *   presentation ──▶ domain ◀── data
 *
 * - domain: pure Kotlin business rules. No Ktor, no serialization engine, no data/presentation imports.
 * - presentation (ViewModels): talks to domain only — never to APIs, DTOs or HTTP.
 * - data: implements domain interfaces; may use Ktor and DTOs.
 */
class ArchitectureTest {

    private val root = File("src/commonMain/kotlin/uz/ttpu/inventar")

    private fun importsIn(layer: String): Map<String, List<String>> =
        File(root, layer).walkTopDown().filter { it.extension == "kt" }.associate { file ->
            file.relativeTo(root).path to file.readLines().filter { it.startsWith("import ") }
        }

    private fun assertNoImports(layer: String, vararg forbidden: String) {
        assertTrue(File(root, layer).isDirectory, "missing layer $layer (run from the shared module)")
        val violations = importsIn(layer).flatMap { (file, imports) ->
            imports.filter { imp -> forbidden.any { imp.startsWith("import $it") } }.map { "$file: $it" }
        }
        assertTrue(violations.isEmpty(), "Layer rule broken in '$layer':\n" + violations.joinToString("\n"))
    }

    @Test
    fun domainDependsOnNothingOuter() =
        assertNoImports("domain", "uz.ttpu.inventar.data", "uz.ttpu.inventar.presentation", "uz.ttpu.inventar.di", "io.ktor")

    @Test
    fun presentationUsesDomainNotData() =
        assertNoImports("presentation", "uz.ttpu.inventar.data", "uz.ttpu.inventar.di", "io.ktor")

    @Test
    fun dataNeverDependsOnPresentation() =
        assertNoImports("data", "uz.ttpu.inventar.presentation", "uz.ttpu.inventar.di")
}
