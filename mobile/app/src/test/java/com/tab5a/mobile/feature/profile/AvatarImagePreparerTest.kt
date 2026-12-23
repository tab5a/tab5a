package com.tab5a.mobile.feature.profile

import org.junit.Assert.assertEquals
import org.junit.Test

class AvatarImagePreparerTest {

    @Test
    fun `computeSampleSize keeps crop side crisp while capping huge dimensions`() {
        assertEquals(1, AvatarImagePreparer.computeSampleSize(800, 600))
        assertEquals(1, AvatarImagePreparer.computeSampleSize(200, 200))
        assertEquals(2, AvatarImagePreparer.computeSampleSize(4032, 3024))
        assertEquals(8, AvatarImagePreparer.computeSampleSize(12000, 9000))
        assertEquals(1, AvatarImagePreparer.computeSampleSize(4000, 800))
        assertEquals(4, AvatarImagePreparer.computeSampleSize(10000, 500))
    }

    @Test
    fun `computeOutputSquareSize upscales small images and caps large ones`() {
        assertEquals(512, AvatarImagePreparer.computeOutputSquareSize(200, 200))
        assertEquals(512, AvatarImagePreparer.computeOutputSquareSize(399, 800))
        assertEquals(400, AvatarImagePreparer.computeOutputSquareSize(400, 400))
        assertEquals(600, AvatarImagePreparer.computeOutputSquareSize(600, 900))
        assertEquals(1024, AvatarImagePreparer.computeOutputSquareSize(3024, 4032))
    }

    @Test
    fun `buildJpegFileName normalizes extension to jpg`() {
        assertEquals("photo.jpg", AvatarImagePreparer.buildJpegFileName("photo.heic"))
        assertEquals("pic.jpg", AvatarImagePreparer.buildJpegFileName("pic.WEBP"))
        assertEquals("avatar.jpg", AvatarImagePreparer.buildJpegFileName("avatar.png"))
        assertEquals("my.photo.jpg", AvatarImagePreparer.buildJpegFileName("my.photo.avif"))
        assertEquals("untitled.jpg", AvatarImagePreparer.buildJpegFileName("untitled"))
        assertEquals("avatar.jpg", AvatarImagePreparer.buildJpegFileName(null))
        assertEquals("avatar.jpg", AvatarImagePreparer.buildJpegFileName("   "))
    }
}
