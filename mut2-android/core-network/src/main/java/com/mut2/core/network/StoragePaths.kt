package com.mut2.core.network

/**
 * Builds Storage object paths that satisfy the live Storage RLS policies:
 *  - avatars, posts, stories: the first folder must be the user's id, e.g. "{uid}/avatar.jpg"
 *  - chat_media: the first folder must be a chat the user belongs to, e.g. "{chat_id}/photo.jpg"
 */
object StoragePaths {

    fun avatar(userId: String, extension: String): String =
        ownedPath(userId, "avatar.${sanitize(extension)}")

    fun post(userId: String, fileName: String): String =
        ownedPath(userId, fileName)

    fun story(userId: String, fileName: String): String =
        ownedPath(userId, fileName)

    fun chatMedia(chatId: String, fileName: String): String {
        requireSegment(chatId, "chat id")
        return "$chatId/${sanitize(fileName)}"
    }

    private fun ownedPath(userId: String, fileName: String): String {
        requireSegment(userId, "user id")
        return "$userId/${sanitize(fileName)}"
    }

    private fun requireSegment(value: String, label: String) {
        require(value.isNotBlank() && !value.contains('/')) { "Invalid $label" }
    }

    /** Keeps letters, digits, dot, dash and underscore. Strips any folder part. */
    private fun sanitize(name: String): String {
        val cleaned = name.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")
        require(cleaned.isNotBlank()) { "Empty file name" }
        return cleaned
    }
}
