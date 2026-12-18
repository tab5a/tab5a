package com.tab5a.backend.config

import org.flywaydb.core.Flyway
import org.flywaydb.core.api.FlywayException
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.UUID
import kotlin.io.path.writeText

class FlywayChecksumRealignmentTest {

    @TempDir
    lateinit var dir: Path

    private val dbUrl = "jdbc:h2:mem:flyway_realign_${UUID.randomUUID()};DB_CLOSE_DELAY=-1;MODE=MySQL"

    private fun flyway(): Flyway = Flyway.configure()
        .dataSource(dbUrl, "sa", "")
        .locations("filesystem:$dir")
        .load()

    private fun writeMigrations(v2: String, v3: String) {
        dir.resolve("V1__create_things.sql").writeText("CREATE TABLE things (id BIGINT NOT NULL);")
        dir.resolve("V2__add_name.sql").writeText(v2)
        dir.resolve("V3__add_note.sql").writeText(v3)
    }

    @Test
    fun `rewritten migration gets its checksum updated and the app can migrate again`() {
        writeMigrations(
            v2 = "ALTER TABLE things ADD COLUMN name VARCHAR(20) NULL;",
            v3 = "ALTER TABLE things ADD COLUMN note VARCHAR(20) NULL;"
        )
        flyway().migrate()

        // same effect, different text: like splitting V22 / V25
        dir.resolve("V2__add_name.sql").writeText("-- rewritten\nALTER TABLE things ADD COLUMN name VARCHAR(20) NULL;")
        assertThrows<FlywayException> { flyway().validate() }

        assertTrue(FlywayChecksumRealignment.realignRewrittenMigrations(flyway(), rewritten = setOf("2")))
        assertDoesNotThrow { flyway().validate() }
        assertDoesNotThrow { flyway().migrate() }
    }

    @Test
    fun `an unexpected edited migration is not repaired and still stops migrate`() {
        writeMigrations(
            v2 = "ALTER TABLE things ADD COLUMN name VARCHAR(20) NULL;",
            v3 = "ALTER TABLE things ADD COLUMN note VARCHAR(20) NULL;"
        )
        flyway().migrate()

        dir.resolve("V2__add_name.sql").writeText("-- rewritten\nALTER TABLE things ADD COLUMN name VARCHAR(20) NULL;")
        dir.resolve("V3__add_note.sql").writeText("-- edited by mistake\nALTER TABLE things ADD COLUMN note VARCHAR(20) NULL;")

        assertFalse(FlywayChecksumRealignment.realignRewrittenMigrations(flyway(), rewritten = setOf("2")))
        assertThrows<FlywayException> { flyway().migrate() }
    }

    @Test
    fun `nothing to do when the checksums already match`() {
        writeMigrations(
            v2 = "ALTER TABLE things ADD COLUMN name VARCHAR(20) NULL;",
            v3 = "ALTER TABLE things ADD COLUMN note VARCHAR(20) NULL;"
        )
        flyway().migrate()

        assertFalse(FlywayChecksumRealignment.realignRewrittenMigrations(flyway(), rewritten = setOf("2")))
    }
}
