package com.tab5a.backend.community.repository

import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostBookmark
import com.tab5a.backend.community.model.PostCategory
import com.tab5a.backend.community.model.PostComment
import com.tab5a.backend.community.model.PostLike
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.core.io.ClassPathResource
import org.springframework.data.domain.PageRequest
import java.sql.DriverManager
import java.sql.SQLException
import java.time.Instant

@DataJpaTest(
    properties = [
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
    ]
)
class ProfileRepositoryTest {

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var postRepository: PostRepository

    @Autowired
    private lateinit var postBookmarkRepository: PostBookmarkRepository

    @Autowired
    private lateinit var postLikeRepository: PostLikeRepository

    @Autowired
    private lateinit var postCommentRepository: PostCommentRepository

    @Test
    fun `bookmarked post queries order by bookmark recency and filter deleted or private posts`() {
        val viewer = userRepository.save(
            User(firebaseUid = "v1", email = "viewer@tab5a.com", name = "Viewer", role = Role.CUSTOMER, handle = "viewer_1")
        )
        val other = userRepository.save(
            User(firebaseUid = "o1", email = "other@tab5a.com", name = "Other", role = Role.VENDOR, bio = "Chef", location = "Gleem")
        )

        val publicOther = postRepository.save(
            Post(authorId = other.id, category = PostCategory.RECIPES, title = "Public", caption = "A", isPublic = true)
        )
        val privateOther = postRepository.save(
            Post(authorId = other.id, category = PostCategory.RECIPES, title = "Secret", caption = "B", isPublic = false)
        )
        val deletedOther = postRepository.save(
            Post(authorId = other.id, category = PostCategory.RECIPES, title = "Gone", caption = "C", isPublic = true, deletedAt = Instant.now())
        )
        val privateOwn = postRepository.save(
            Post(authorId = viewer.id, category = PostCategory.QA, title = "Draft", caption = "D", isPublic = false)
        )

        val t1 = Instant.parse("2026-12-10T10:00:00Z")
        val t2 = Instant.parse("2026-12-11T10:00:00Z")
        postBookmarkRepository.saveAll(
            listOf(
                PostBookmark(userId = viewer.id, postId = publicOther.id!!, createdAt = t1),
                PostBookmark(userId = viewer.id, postId = privateOther.id!!, createdAt = t2),
                PostBookmark(userId = viewer.id, postId = deletedOther.id!!, createdAt = t2),
                PostBookmark(userId = viewer.id, postId = privateOwn.id!!, createdAt = t2)
            )
        )
        postLikeRepository.save(PostLike(userId = viewer.id, postId = publicOther.id!!))
        postCommentRepository.save(PostComment(postId = publicOther.id!!, authorId = other.id, content = "Enjoy!"))

        val visibleCount = postBookmarkRepository.countVisibleByUserId(viewer.id)
        val visiblePage = postBookmarkRepository.findVisibleBookmarkedPosts(viewer.id, PageRequest.of(0, 10))
        val likedIds = postLikeRepository.findLikedPostIds(viewer.id, listOf(publicOther.id!!, privateOwn.id!!))
        val comments = postCommentRepository.findAllByPostIdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(
            publicOther.id!!,
            PageRequest.of(0, 10)
        )

        assertEquals(2L, visibleCount)
        assertEquals(listOf(privateOwn.id, publicOther.id), visiblePage.content.map { it.id })
        assertEquals(listOf(publicOther.id), likedIds)
        assertEquals(1, comments.content.size)
        assertEquals("Enjoy!", comments.content.single().content)
        assertEquals(1L, postRepository.countByAuthorIdAndDeletedAtIsNull(viewer.id))
        assertEquals(2L, postRepository.countByAuthorIdAndDeletedAtIsNull(other.id))
    }

    @Test
    fun `V32 migration SQL executes cleanly in H2 MySQL mode and enforces unique non-null handles`() {
        val v32Sql = ClassPathResource("db/migration/V32__add_profile_fields_and_post_title.sql")
            .inputStream.bufferedReader().use { it.readText() }

        DriverManager.getConnection("jdbc:h2:mem:v32_check;MODE=MySQL;DATABASE_TO_LOWER=TRUE", "sa", "").use { conn ->
            conn.createStatement().use { stmt ->
                stmt.execute("CREATE TABLE users (id BIGINT AUTO_INCREMENT PRIMARY KEY, email VARCHAR(255) NOT NULL)")
                stmt.execute("CREATE TABLE posts (id BIGINT AUTO_INCREMENT PRIMARY KEY, caption VARCHAR(1000) NULL)")
                v32Sql.split(';')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { sql -> stmt.execute(sql) }

                // Multiple NULL handles are allowed
                stmt.execute("INSERT INTO users (email, handle) VALUES ('a@tab5a.com', NULL)")
                stmt.execute("INSERT INTO users (email, handle) VALUES ('b@tab5a.com', NULL)")
                // Unique non-null handle succeeds once, fails on duplicate
                stmt.execute("INSERT INTO users (email, handle, bio, location) VALUES ('c@tab5a.com', 'salma', 'Hi', 'Gleem')")
                assertThrows(SQLException::class.java) {
                    stmt.execute("INSERT INTO users (email, handle) VALUES ('d@tab5a.com', 'salma')")
                }
                stmt.execute("INSERT INTO posts (title, caption) VALUES ('Semit', 'Warm bread')")
            }
        }
    }
}
