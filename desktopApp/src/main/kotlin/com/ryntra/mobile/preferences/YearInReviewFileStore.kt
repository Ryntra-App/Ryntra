package com.ryntra.mobile.preferences

import com.ryntra.shared.model.YearInReviewStore
import java.io.File
import java.io.IOException

/**
 * Finished year-in-review stories, one JSON file each. The cache is only a shortcut: a
 * file that cannot be read or written just means the story is built again.
 */
class YearInReviewFileStore(private val directory: File) : YearInReviewStore {
    override fun read(key: String): String? = try {
        file(key).takeIf(File::isFile)?.readText()
    } catch (e: IOException) {
        null
    }

    override fun write(key: String, value: String) {
        try {
            directory.mkdirs()
            // Written beside the real file first, so a crash mid-write never leaves half a story
            val partial = File(directory, "$key.partial")
            partial.writeText(value)
            val target = file(key)
            if (!partial.renameTo(target)) {
                target.delete()
                partial.renameTo(target)
            }
        } catch (e: IOException) {
            // Not kept this time; the next open builds it again
        }
    }

    private fun file(key: String) = File(directory, "$key.json")
}
