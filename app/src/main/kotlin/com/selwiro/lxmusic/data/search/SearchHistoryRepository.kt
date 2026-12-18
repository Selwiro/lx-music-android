package com.selwiro.lxmusic.data.search

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

interface SearchHistoryRepository {
    suspend fun load(): List<String>

    suspend fun add(query: String): List<String>

    suspend fun clear()
}

@Singleton
class SharedPreferencesSearchHistoryRepository @Inject constructor(
    @ApplicationContext context: Context,
) : SearchHistoryRepository {
    private val preferences =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override suspend fun load(): List<String> = withContext(Dispatchers.IO) {
        readHistory()
    }

    override suspend fun add(query: String): List<String> = withContext(Dispatchers.IO) {
        val normalized = normalize(query)
        if (normalized.isEmpty()) return@withContext readHistory()
        val updated = (listOf(normalized) + readHistory().filterNot {
            it.equals(normalized, ignoreCase = true)
        }).take(MAX_HISTORY)
        preferences.edit {
            putString(KEY_WORDS, updated.joinToString(SEPARATOR))
        }
        updated
    }

    override suspend fun clear() {
        withContext(Dispatchers.IO) {
            preferences.edit { remove(KEY_WORDS) }
        }
    }

    private fun readHistory(): List<String> =
        preferences.getString(KEY_WORDS, null)
            ?.split(SEPARATOR)
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            ?.take(MAX_HISTORY)
            .orEmpty()

    private fun normalize(query: String): String =
        query.trim()
            .replace('\n', ' ')
            .replace('\r', ' ')
            .replace(SEPARATOR, " ")
            .trim()

    private companion object {
        const val PREFERENCES_NAME = "search_history"
        const val KEY_WORDS = "words"
        const val SEPARATOR = "\u001F"
        const val MAX_HISTORY = 10
    }
}
