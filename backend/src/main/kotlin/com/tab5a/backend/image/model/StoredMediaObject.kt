package com.tab5a.backend.image.model

data class StoredMediaObject(
    val bytes: ByteArray,
    val contentType: String,
    val eTag: String? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StoredMediaObject) return false
        return bytes.contentEquals(other.bytes) &&
            contentType == other.contentType &&
            eTag == other.eTag
    }

    override fun hashCode(): Int {
        var result = bytes.contentHashCode()
        result = 31 * result + contentType.hashCode()
        result = 31 * result + (eTag?.hashCode() ?: 0)
        return result
    }
}
