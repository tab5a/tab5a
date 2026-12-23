package com.tab5a.backend.config

import org.flywaydb.core.Flyway
import org.flywaydb.core.api.ErrorCode
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * V22, V25, V27, V29 and V30 were rewritten as one change per statement (same effect on MySQL) so the H2 test database
 * can run them. Databases that already ran the old files still hold the old checksums, which would make
 * Flyway refuse to start.
 *
 * Before migrating, this updates the stored checksums, but only when every checksum mismatch is on one of
 * those rewritten migrations. Any other edited migration still stops startup as usual, so Flyway keeps
 * checking everything else.
 */
@Configuration
class FlywayChecksumRealignment {

    @Bean
    fun flywayMigrationStrategy(): FlywayMigrationStrategy = FlywayMigrationStrategy { flyway ->
        realignRewrittenMigrations(flyway)
        flyway.migrate()
    }

    companion object {
        private val log = LoggerFactory.getLogger(FlywayChecksumRealignment::class.java)

        /** Migrations rewritten on purpose after they had already run on team databases. */
        val REWRITTEN_MIGRATIONS = setOf("22", "25", "27", "29", "30")

        /** Returns true when the stored checksums were updated. */
        fun realignRewrittenMigrations(flyway: Flyway, rewritten: Set<String> = REWRITTEN_MIGRATIONS): Boolean {
            val mismatches = flyway.validateWithResult().invalidMigrations
                .filter { it.errorDetails?.errorCode == ErrorCode.CHECKSUM_MISMATCH }
            if (mismatches.isEmpty()) return false

            val unexpected = mismatches.filter { it.version !in rewritten }
            if (unexpected.isNotEmpty()) {
                // leave it to migrate(), which reports the mismatch and stops startup
                log.warn("Checksum mismatch on migrations {} is not expected; not repairing", unexpected.map { it.version })
                return false
            }

            log.info("Updating stored checksums for rewritten migrations {}", mismatches.map { it.version })
            flyway.repair()
            return true
        }
    }
}
