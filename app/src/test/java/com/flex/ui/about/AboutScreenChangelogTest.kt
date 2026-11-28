package com.flex.ui.about

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException

class AboutScreenChangelogTest {

    @Test
    fun `loadChangelogSections parses at most 3 sections and maps Unreleased to Aktuell`() {
        val markdown = """
            # Changelog

            ## [Unreleased]
            ### Added
            - Vorschau auf neue Funktion

            ## [2.1.0] - 2026-10-01
            ### Fixed
            - Fehler behoben

            ## [2.0.0] - 2026-09-01
            ### Changed
            - Neues Design

            ## [1.9.0] - 2026-08-01
            ### Added
            - Ältere Funktion
        """.trimIndent()

        val sections = loadChangelogSections {
            ByteArrayInputStream(markdown.toByteArray())
        }

        assertThat(sections).hasSize(3)
        assertThat(sections[0].version).isEqualTo("Aktuell")
        assertThat(sections[0].date).isEmpty()
        assertThat(sections[0].groups["Added"]).containsExactly("Vorschau auf neue Funktion")
        assertThat(sections[1].version).isEqualTo("2.1.0")
        assertThat(sections[1].date).isEqualTo("2026-10-01")
        assertThat(sections[2].version).isEqualTo("2.0.0")
    }

    @Test
    fun `loadChangelogSections returns emptyList when opening asset throws IOException`() {
        val sections = loadChangelogSections {
            throw IOException("Missing asset")
        }

        assertThat(sections).isEmpty()
    }

    @Test
    fun `loadChangelogSections parses bundled changelog cleanly without manual beta bump entry`() {
        val changelogFile = listOf(
            File("src/main/assets/changelog.md"),
            File("app/src/main/assets/changelog.md")
        ).firstOrNull { it.isFile }
            ?: error("Could not locate app/src/main/assets/changelog.md from ${File(".").absolutePath}")

        val sections = changelogFile.inputStream().use { stream ->
            loadChangelogSections { stream }
        }

        assertThat(sections).isNotEmpty()
        assertThat(sections.first().version).isEqualTo("Aktuell")
        assertThat(sections.first().groups).isNotEmpty()
        sections.first().groups.values.forEach { items ->
            assertThat(items).isNotEmpty()
        }
        val allItems = sections.flatMap { it.groups.values }.flatten()
        assertThat(allItems).doesNotContain("Deduplicate architecture, fix bugs, and bump to 2.1.0-beta.1")
        allItems.forEach { item ->
            assertThat(item).doesNotContain("2.1.0-beta.1")
        }
    }
}
