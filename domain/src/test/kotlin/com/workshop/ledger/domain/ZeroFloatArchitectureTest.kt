package com.workshop.ledger.domain

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Acceptance Criteria #3: Architecture/Lint gate verifying ZERO IEEE-754 Float/Double
 * usage anywhere in the :domain module source files.
 */
class ZeroFloatArchitectureTest {

    @Test
    fun zeroFloatOrDoubleInDomainMainSources() {
        val candidateDirs = listOf(
            File("src/main/kotlin"),
            File("domain/src/main/kotlin")
        )
        val sourceRoot = candidateDirs.firstOrNull { it.exists() }
            ?: error("Could not locate :domain main source dir from ${File(".").absolutePath}")

        val ktFiles = sourceRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue("Expected :domain Kotlin files", ktFiles.isNotEmpty())

        val forbidden = listOf(
            Regex("\\bFloat\\b") to "IEEE-754 Float type is strictly forbidden in :domain",
            Regex("\\bDouble\\b") to "IEEE-754 Double type is strictly forbidden in :domain",
            Regex("\\.toFloat\\s*\\(") to ".toFloat() is forbidden in :domain",
            Regex("\\.toDouble\\s*\\(") to ".toDouble() is forbidden in :domain",
            Regex("\\bMath\\.round\\s*\\(") to "Math.round() is forbidden in :domain",
            Regex("\\bparseFloat\\s*\\(") to "parseFloat() is forbidden in :domain"
        )

        val violations = ArrayList<String>()
        for (file in ktFiles) {
            file.readLines().forEachIndexed { idx, line ->
                val trimmed = line.trim()
                if (trimmed.startsWith("//") || trimmed.startsWith("/*") || trimmed.startsWith("*")) {
                    return@forEachIndexed
                }
                for ((regex, reason) in forbidden) {
                    if (regex.containsMatchIn(line)) {
                        violations.add("${file.name}:${idx + 1} -> $reason ($trimmed)")
                    }
                }
            }
        }

        assertTrue(
            "Zero-Float Architecture Gate FAILED:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )
    }
}
