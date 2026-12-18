package com.tab5a.backend.config

import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.UserFollow
import com.tab5a.backend.community.repository.FollowGraphRepository
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

/**
 * Idempotently seeds sample community accounts and follow relationships so followers,
 * following, pending follow requests, and public profiles can be exercised locally.
 * Guarded by both profile (!prod & !test) and explicit opt-in property.
 */
@Component
@Profile("!prod & !test")
@ConditionalOnProperty(
    name = ["app.community.seed-follows"],
    havingValue = "true",
    matchIfMissing = false
)
class CommunitySeedRunner(
    private val userRepository: UserRepository,
    private val followGraphRepository: FollowGraphRepository,
    @Value("\${app.community.seed-follows-target-email:}")
    private val targetEmail: String = ""
) : ApplicationRunner {

    private val log = LoggerFactory.getLogger(CommunitySeedRunner::class.java)

    @Transactional
    override fun run(args: ApplicationArguments) {
        val specs = listOf(
            SeedMember("seed-community-salma", "salma.seed@tab5a.local", "Salma Mostafa", "salma_eats", "Home baker sharing flaky feteer and heritage Egyptian pastries.", "Maadi, Cairo", isPrivate = false, isVerified = true),
            SeedMember("seed-community-karim", "karim.seed@tab5a.local", "Karim Hassan", "karim_cooks", "Weekend grill master and slow-cooked tagine enthusiast.", "Dokki, Giza", isPrivate = false, isVerified = false),
            SeedMember("seed-community-nada", "nada.seed@tab5a.local", "Nada Ibrahim", "nada_kitchen", "Healthy bowls, baladi salads, and quick weeknight dinners.", "Mansoura, Dakahlia", isPrivate = false, isVerified = false),
            SeedMember("seed-community-tarek", "tarek.seed@tab5a.local", "Tarek Mansour", "tarek_tastes", "Always hunting for the best homemade koshary and hawawshi.", "Tanta, Gharbia", isPrivate = false, isVerified = true),
            SeedMember("seed-community-yasmin", "yasmin.seed@tab5a.local", "Yasmin Adel", "yasmin_bakes", "Sourdough, basbousa, and pistachio desserts made from scratch.", "Zagazig, Sharqia", isPrivate = false, isVerified = false),
            SeedMember("seed-community-omar", "omar.seed@tab5a.local", "Omar Farouk", "omar_table", "Collecting family recipes from across Upper and Lower Egypt.", "Ismailia, Ismailia", isPrivate = false, isVerified = false),
            SeedMember("seed-community-hana", "hana.seed@tab5a.local", "Hana Samir", "hana_spices", "Spice blends, pickles, and Sunday family feasts.", "Port Fouad, Port Said", isPrivate = false, isVerified = false),
            SeedMember("seed-community-youssef", "youssef.seed@tab5a.local", "Youssef Nabil", "youssef_private", "Private food diary and experimental home recipes.", "Minya, Minya", isPrivate = true, isVerified = false),
            SeedMember("seed-community-laila", "laila.seed@tab5a.local", "Laila Sherif", "laila_flavors", "Upper Egyptian sun bread, fattah, and hearty stews.", "Asyut, Asyut", isPrivate = false, isVerified = false),
            SeedMember("seed-community-amir", "amir.seed@tab5a.local", "Amir Magdy", "amir_nubian", "Sharing Nubian coffee rituals and homemade Nile dishes.", "Aswan, Aswan", isPrivate = false, isVerified = false)
        )

        val members = specs.map(::ensureMember)
        val touchedUserIds = members.mapTo(LinkedHashSet()) { it.id }
        var createdEdges = 0

        // Seed follow graph among the sample accounts
        val internalEdges = listOf(
            0 to 1, 0 to 2, 0 to 4,
            1 to 0, 1 to 3, 1 to 5,
            2 to 0, 2 to 4, 2 to 6,
            3 to 0, 3 to 1,
            4 to 0, 4 to 2, 4 to 9,
            5 to 3, 5 to 6,
            6 to 0, 6 to 9,
            8 to 0, 8 to 9,
            9 to 4, 9 to 8
        )
        internalEdges.forEach { (fromIdx, toIdx) ->
            if (ensureFollow(members[fromIdx].id, members[toIdx].id, FollowStatus.ACCEPTED)) {
                createdEdges++
            }
        }
        // One sample pending edge toward the private seeded account
        if (ensureFollow(members[0].id, members[7].id, FollowStatus.PENDING)) {
            createdEdges++
        }

        val cleanedTargetEmail = targetEmail.trim()
        if (cleanedTargetEmail.isNotEmpty()) {
            val targetUser = userRepository.findByEmailIgnoreCase(cleanedTargetEmail).orElse(null)
            if (targetUser == null || targetUser.isDeleted) {
                log.warn("CommunitySeedRunner: target email '{}' not found — skipping target edges", cleanedTargetEmail)
            } else {
                touchedUserIds.add(targetUser.id)
                // 8 accepted followers (members 0..7, including private member 7)
                for (i in 0..7) {
                    if (members[i].id != targetUser.id && ensureFollow(members[i].id, targetUser.id, FollowStatus.ACCEPTED)) {
                        createdEdges++
                    }
                }
                // 5 accepted following (members 0..4)
                for (i in 0..4) {
                    if (members[i].id != targetUser.id && ensureFollow(targetUser.id, members[i].id, FollowStatus.ACCEPTED)) {
                        createdEdges++
                    }
                }
                // 2 pending incoming follow requests (members 8..9)
                for (i in 8..9) {
                    if (members[i].id != targetUser.id && ensureFollow(members[i].id, targetUser.id, FollowStatus.PENDING)) {
                        createdEdges++
                    }
                }
            }
        }

        recomputeCounts(touchedUserIds)
        log.info(
            "CommunitySeedRunner: ensured {} sample members, inserted {} new follow edges, synced counts for {} users",
            members.size,
            createdEdges,
            touchedUserIds.size
        )
    }

    private fun ensureMember(spec: SeedMember): User {
        return userRepository.findByFirebaseUid(spec.firebaseUid).orElseGet {
            userRepository.findByEmailIgnoreCase(spec.email).orElseGet {
                userRepository.save(
                    User(
                        firebaseUid = spec.firebaseUid,
                        email = spec.email,
                        role = Role.CUSTOMER,
                        name = spec.name,
                        handle = spec.handle,
                        bio = spec.bio,
                        location = spec.location,
                        isPrivate = spec.isPrivate,
                        isVerified = spec.isVerified
                    )
                )
            }
        }
    }

    private fun ensureFollow(followerId: Long, followingId: Long, status: FollowStatus): Boolean {
        if (followerId == followingId) return false
        val existing = followGraphRepository.findByFollowerIdAndFollowingId(followerId, followingId)
        if (existing != null) return false
        val now = Instant.now()
        followGraphRepository.save(
            UserFollow(
                followerId = followerId,
                followingId = followingId,
                status = status,
                createdAt = now,
                updatedAt = now
            )
        )
        return true
    }

    private fun recomputeCounts(userIds: Set<Long>) {
        if (userIds.isEmpty()) return
        val users = userRepository.findAllById(userIds)
        users.forEach { user ->
            user.followersCount = followGraphRepository.countByFollowingIdAndStatus(user.id, FollowStatus.ACCEPTED).toInt()
            user.followingCount = followGraphRepository.countByFollowerIdAndStatus(user.id, FollowStatus.ACCEPTED).toInt()
        }
        userRepository.saveAll(users)
    }

    private data class SeedMember(
        val firebaseUid: String,
        val email: String,
        val name: String,
        val handle: String,
        val bio: String,
        val location: String,
        val isPrivate: Boolean,
        val isVerified: Boolean
    )
}
