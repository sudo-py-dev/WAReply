// Guards the sources against leftover merge markers.
package com.wareply.app

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProjectGuardsTest {
    private fun file(path: String): File =
        listOf(path, "../$path").map(::File).first { it.exists() }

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
