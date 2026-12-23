package com.tab5a.backend.community.repository

import com.tab5a.backend.community.model.PostComment
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface PostCommentRepository : JpaRepository<PostComment, Long> {
    fun findAllByPostIdOrderByCreatedAtDesc(postId: Long, pageable: Pageable): Page<PostComment>
    fun findFirstByPostIdOrderByCreatedAtDesc(postId: Long): PostComment?
    fun findAllByPostIdOrderByCreatedAtAscIdAsc(
        postId: Long,
        pageable: Pageable
    ): Page<PostComment>

    fun findAllByPostIdAndParentCommentIdIsNullOrderByCreatedAtAscIdAsc(
        postId: Long,
        pageable: Pageable
    ): Page<PostComment>

    fun findAllByParentCommentIdInOrderByCreatedAtAscIdAsc(
        parentCommentIds: Collection<Long>
    ): List<PostComment>

    @Query(
        """
        SELECT c FROM PostComment c
        WHERE c.postId IN :postIds
          AND c.id = (SELECT MAX(c2.id) FROM PostComment c2 WHERE c2.postId = c.postId)
        """
    )
    fun findLatestByPostIdIn(@Param("postIds") postIds: Collection<Long>): List<PostComment>

    @Modifying
    @Query("DELETE FROM PostComment c WHERE c.parentCommentId = :parentId")
    fun deleteByParentCommentIdReturningCount(@Param("parentId") parentId: Long): Int

    @Modifying
    @Query("DELETE FROM PostComment c WHERE c.id = :commentId")
    fun deleteByIdReturningCount(@Param("commentId") commentId: Long): Int
}
