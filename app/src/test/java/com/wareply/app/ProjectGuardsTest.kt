// Guards for how the project is kept in shape: style rules, the allowed-apps check and merge markers.
package com.wareply.app

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProjectGuardsTest {
    private fun file(path: String): File =
        listOf(path, "../$path").map(::File).first { it.exists() }

    private fun source(path: String) = file("app/src/main/java/com/wareply/app/$path").readText()

    @Test fun `the style rules are in the repository`() {
        val config = file(".editorconfig").readText()
        assertTrue(config.contains("ktlint_code_style"))
        assertTrue(config.contains("max_line_length"))
    }

    @Test fun `the listener only answers apps the user allowed`() {
        assertTrue(source("service/ReplyListener.kt").contains("ChatPackages.isAllowed("))
    }

    @Test fun `no source file is left with merge markers`() {
        val markers = listOf("<".repeat(7) + " ", ">".repeat(7) + " ")
        file("app/src").walkTopDown().filter { it.isFile && it.extension in setOf("kt", "xml") }.forEach { f ->
            val lines = f.readLines()
            markers.forEach { marker ->
                assertTrue("${f.name} has a merge marker", lines.none { it.startsWith(marker) })
            }
        }
    }
}
