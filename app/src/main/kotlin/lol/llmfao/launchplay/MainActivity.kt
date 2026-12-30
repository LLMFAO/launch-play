package lol.llmfao.launchplay

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import android.app.Application
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import lol.llmfao.launchplay.data.SessionStore
import lol.llmfao.launchplay.player.PlaybackService
import lol.llmfao.launchplay.player.PlayerHub
import lol.llmfao.launchplay.ui.LaunchApp
import lol.llmfao.launchplay.ui.LaunchModel
import lol.llmfao.launchplay.ui.PlayLoad
import lol.llmfao.launchplay.ui.theme.LaunchPlayTheme
import lol.llmfao.launchplay.ui.theme.PaletteState
import lol.llmfao.launchplay.ui.theme.Paper
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class LaunchPlayApp : Application(), ImageLoaderFactory {
  override fun newImageLoader(): ImageLoader {
    return ImageLoader.Builder(this).okHttpClient(coverClient(SessionStore(this))).crossfade(false).build()
  }
}

class MainActivity : ComponentActivity() {
  private var controllerFuture: ListenableFuture<MediaController>? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val scrim = PaletteState.apply(SessionStore(this).skin()).let { PaletteState.active.paper.toArgb() }
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.light(scrim, scrim),
      navigationBarStyle = SystemBarStyle.light(scrim, scrim),
    )
    if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
      requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 10)
    }
    setContent {
      LaunchPlayTheme {
        val scrim = Paper.toArgb()
        SideEffect {
          enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(scrim, scrim),
            navigationBarStyle = SystemBarStyle.light(scrim, scrim),
          )
        }
        val model: LaunchModel = viewModel()
        PlaySink(model)
        LaunchApp(model)
      }
    }
  }

  override fun onStart() {
    super.onStart()
    val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
    val future = MediaController.Builder(this, token).buildAsync()
    controllerFuture = future
    future.addListener({
      if (isDestroyed) {
        MediaController.releaseFuture(future)
        return@addListener
      }
      val controller = runCatching { future.get() }.getOrNull() ?: return@addListener
      PlayerHub.controller = controller
      PlayerHub.ready.value = true
      controller.addListener(object : androidx.media3.common.Player.Listener {
        override fun onEvents(player: androidx.media3.common.Player, events: androidx.media3.common.Player.Events) {
          PlayerHub.publish(player)
        }
      })
      PlayerHub.publish(controller)
    }, ContextCompat.getMainExecutor(this))
  }

  override fun onStop() {
    controllerFuture?.let { MediaController.releaseFuture(it) }
    controllerFuture = null
    PlayerHub.controller = null
    PlayerHub.ready.value = false
    super.onStop()
  }
}

@Composable
private fun PlaySink(model: LaunchModel) {
  LaunchedEffect(model) {
    model.plays.collect { load ->
      if (load.items.isEmpty()) return@collect
      applyPlay(load)
    }
  }
}

private suspend fun applyPlay(load: PlayLoad) {
  val started = android.os.SystemClock.elapsedRealtime()
  while (PlayerHub.controller == null) {
    if (!kotlinx.coroutines.currentCoroutineContext().isActive) return
    if (android.os.SystemClock.elapsedRealtime() - started > 8_000) return
    delay(40)
  }
  val player = PlayerHub.controller ?: return
  val index = load.index.coerceIn(0, load.items.lastIndex)
  player.setMediaItems(load.items, index, load.positionMs.coerceAtLeast(0))
  player.prepare()
  player.play()
}

private fun coverClient(store: SessionStore): OkHttpClient {
  return OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(30, TimeUnit.SECONDS)
    .addInterceptor { chain ->
      val request = chain.request()
      val token = store.token()
      val host = store.baseUrl().toHttpUrlOrNull()?.host
      if (token.isNotBlank() && host != null && request.url.host == host) {
        chain.proceed(request.newBuilder().header("Authorization", "Bearer $token").build())
      } else {
        chain.proceed(request)
      }
    }
    .build()
}
