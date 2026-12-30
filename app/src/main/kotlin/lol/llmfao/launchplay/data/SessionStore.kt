package lol.llmfao.launchplay.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.util.UUID
import kotlinx.coroutines.flow.MutableSharedFlow

object SessionBus {
  val ticks = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

  fun poke() {
    ticks.tryEmit(Unit)
  }
}

class SessionStore(context: Context) {
  private val app = context.applicationContext
  private val plain = app.getSharedPreferences(PLAIN, Context.MODE_PRIVATE)
  private val secret: SharedPreferences = openSecret(app, plain)

  fun baseUrl(): String = plain.getString(KEY_URL, DEFAULT_URL) ?: DEFAULT_URL

  fun setBaseUrl(url: String) {
    plain.edit().putString(KEY_URL, url.trim().trimEnd('/')).apply()
    SessionBus.poke()
  }

  fun token(): String = secret.getString(KEY_TOKEN, "") ?: ""

  fun setToken(token: String) {
    secret.edit().putString(KEY_TOKEN, token).apply()
    SessionBus.poke()
  }

  fun clearToken() {
    secret.edit().remove(KEY_TOKEN).apply()
    SessionBus.poke()
  }

  fun quality(): String = plain.getString(KEY_QUALITY, "auto") ?: "auto"

  fun setQuality(value: String) {
    plain.edit().putString(KEY_QUALITY, value).apply()
  }

  fun skin(): String = plain.getString(KEY_SKIN, "eink") ?: "eink"

  fun setSkin(value: String) {
    plain.edit().putString(KEY_SKIN, value).apply()
  }

  fun playerId(): String {
    val existing = plain.getString(KEY_PLAYER, null)
    if (existing != null) return existing
    val created = UUID.randomUUID().toString()
    plain.edit().putString(KEY_PLAYER, created).apply()
    return created
  }

  private fun openSecret(context: Context, fallback: SharedPreferences): SharedPreferences {
    return try {
      val master = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
      EncryptedSharedPreferences.create(
        context,
        SECRET,
        master,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
      )
    } catch (_: Exception) {
      fallback
    }
  }

  companion object {
    const val DEFAULT_URL = ""
    private const val PLAIN = "launch_play"
    private const val SECRET = "launch_play_secret"
    private const val KEY_URL = "base_url"
    private const val KEY_TOKEN = "device_token"
    private const val KEY_QUALITY = "quality"
    private const val KEY_SKIN = "skin"
    private const val KEY_PLAYER = "player_id"
  }
}
