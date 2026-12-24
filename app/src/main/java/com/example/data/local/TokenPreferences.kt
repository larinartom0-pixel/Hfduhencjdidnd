package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "gitforge_prefs")

class TokenPreferences(private val context: Context) {

    companion object {
        private const val KEY_ALIAS = "gitforge_pat_aes_key"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        private val KEY_ENCRYPTED_PAT = stringPreferencesKey("encrypted_pat")
        private val KEY_RECENT_REPOS = stringSetPreferencesKey("recent_repos")
        private val KEY_DARK_THEME = booleanPreferencesKey("dark_theme")
        private val KEY_EDITOR_FONT_SP = intPreferencesKey("editor_font_sp")
        private val KEY_WORD_WRAP = booleanPreferencesKey("word_wrap")
        private val KEY_DRAFT_FOLDERS = stringSetPreferencesKey("draft_folders")

        fun draftKey(repoFullName: String, branch: String, folderPath: String): String {
            return "${repoFullName.trim()}::${branch.trim()}::${folderPath.trim('/')}"
        }
    }

    val tokenFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        val stored = prefs[KEY_ENCRYPTED_PAT] ?: return@map null
        decryptToken(stored)
    }

    val recentReposFlow: Flow<List<String>> = context.dataStore.data.map { prefs ->
        (prefs[KEY_RECENT_REPOS] ?: emptySet()).toList().sorted()
    }

    val darkThemeFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_DARK_THEME] ?: true
    }

    val editorFontSpFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_EDITOR_FONT_SP] ?: 13
    }

    val wordWrapFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_WORD_WRAP] ?: false
    }

    val draftFoldersFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[KEY_DRAFT_FOLDERS] ?: emptySet()
    }

    suspend fun saveToken(token: String) {
        val trimmed = token.trim()
        val encrypted = encryptToken(trimmed)
        context.dataStore.edit { prefs ->
            prefs[KEY_ENCRYPTED_PAT] = encrypted
        }
    }

    suspend fun clearToken() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_ENCRYPTED_PAT)
        }
    }

    suspend fun addRecentRepo(fullName: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_RECENT_REPOS]?.toMutableSet() ?: mutableSetOf()
            current.add(fullName)
            if (current.size > 12) {
                current.remove(current.first())
            }
            prefs[KEY_RECENT_REPOS] = current
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_DARK_THEME] = enabled
        }
    }

    suspend fun setEditorFontSp(sp: Int) {
        context.dataStore.edit { prefs ->
            prefs[KEY_EDITOR_FONT_SP] = sp.coerceIn(10, 22)
        }
    }

    suspend fun setWordWrap(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_WORD_WRAP] = enabled
        }
    }

    suspend fun addDraftFolder(repoFullName: String, branch: String, folderPath: String) {
        val cleanPath = folderPath.trim('/')
        if (cleanPath.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_DRAFT_FOLDERS]?.toMutableSet() ?: mutableSetOf()
            current.add(draftKey(repoFullName, branch, cleanPath))
            prefs[KEY_DRAFT_FOLDERS] = current
        }
    }

    suspend fun removeDraftFolderAndChildren(repoFullName: String, branch: String, folderPath: String) {
        val cleanPath = folderPath.trim('/')
        val prefix = "${repoFullName.trim()}::${branch.trim()}::"
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_DRAFT_FOLDERS] ?: return@edit
            val updated = current.filterNot { entry ->
                if (!entry.startsWith(prefix)) return@filterNot false
                val path = entry.removePrefix(prefix)
                path == cleanPath || path.startsWith("$cleanPath/")
            }.toSet()
            prefs[KEY_DRAFT_FOLDERS] = updated
        }
    }

    /**
     * Automatically clears any local draft folders that now contain a real committed file on GitHub.
     */
    suspend fun clearDraftFoldersCoveredByFile(repoFullName: String, branch: String, committedFilePath: String) {
        val cleanFile = committedFilePath.trim('/')
        val prefix = "${repoFullName.trim()}::${branch.trim()}::"
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_DRAFT_FOLDERS] ?: return@edit
            val updated = current.filterNot { entry ->
                if (!entry.startsWith(prefix)) return@filterNot false
                val draftPath = entry.removePrefix(prefix)
                DraftFolderHelper.isDraftCoveredByFile(draftPath, cleanFile)
            }.toSet()
            if (updated.size != current.size) {
                prefs[KEY_DRAFT_FOLDERS] = updated
            }
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encryptToken(plain: String): String {
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val dataB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
            "v1:$ivB64:$dataB64"
        } catch (_: Exception) {
            // Fallback for test environments without AndroidKeyStore provider
            "raw:" + Base64.encodeToString(plain.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        }
    }

    private fun decryptToken(stored: String): String? {
        return try {
            when {
                stored.startsWith("v1:") -> {
                    val parts = stored.split(":")
                    if (parts.size != 3) return null
                    val iv = Base64.decode(parts[1], Base64.NO_WRAP)
                    val data = Base64.decode(parts[2], Base64.NO_WRAP)
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
                    String(cipher.doFinal(data), Charsets.UTF_8)
                }
                stored.startsWith("raw:") -> {
                    String(Base64.decode(stored.removePrefix("raw:"), Base64.NO_WRAP), Charsets.UTF_8)
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }
}

object DraftFolderHelper {
    /**
     * Returns true if [committedFilePath] lives inside [draftFolderPath] (or equals it).
     */
    fun isDraftCoveredByFile(draftFolderPath: String, committedFilePath: String): Boolean {
        val draft = draftFolderPath.trim('/')
        val file = committedFilePath.trim('/')
        if (draft.isEmpty() || file.isEmpty()) return false
        return file == draft || file.startsWith("$draft/")
    }

    /**
     * Computes immediate child draft folder names (and full relative paths) inside [currentPath]
     * for the given [repoFullName] and [branch].
     */
    fun directChildDraftPaths(
        allDraftEntries: Set<String>,
        repoFullName: String,
        branch: String,
        currentPath: String
    ): List<String> {
        val prefix = "${repoFullName.trim()}::${branch.trim()}::"
        val cleanCurrent = currentPath.trim('/')
        val result = linkedSetOf<String>()

        allDraftEntries.forEach { entry ->
            if (!entry.startsWith(prefix)) return@forEach
            val draftPath = entry.removePrefix(prefix).trim('/')
            if (draftPath.isEmpty()) return@forEach

            if (cleanCurrent.isEmpty()) {
                val firstSeg = draftPath.substringBefore('/')
                if (firstSeg.isNotEmpty()) result.add(firstSeg)
            } else if (draftPath.startsWith("$cleanCurrent/")) {
                val remainder = draftPath.removePrefix("$cleanCurrent/")
                val nextSeg = remainder.substringBefore('/')
                if (nextSeg.isNotEmpty()) result.add("$cleanCurrent/$nextSeg")
            }
        }
        return result.sortedBy { it.lowercase() }
    }
}

