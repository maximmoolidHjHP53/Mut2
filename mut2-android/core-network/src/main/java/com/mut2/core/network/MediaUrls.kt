package com.mut2.core.network

object MediaUrls {

    /**
     * Turns a stored value into a URL Coil can load.
     * Full http(s) URLs are returned unchanged. Bare paths become public Storage URLs
     * inside [bucket]. Blank values return null, so the UI can show its placeholder.
     */
    fun publicUrl(stored: String?, bucket: String): String? {
        val value = stored?.trim().orEmpty()
        if (value.isEmpty()) return null
        if (value.startsWith("http://") || value.startsWith("https://")) return value
        return "${BuildConfig.SUPABASE_URL}/storage/v1/object/public/$bucket/$value"
    }
}
