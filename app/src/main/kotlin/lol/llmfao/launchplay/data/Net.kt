package lol.llmfao.launchplay.data

import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

object Net {
  val http: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(20, TimeUnit.SECONDS)
    .readTimeout(90, TimeUnit.SECONDS)
    .writeTimeout(30, TimeUnit.SECONDS)
    .callTimeout(0, TimeUnit.SECONDS)
    .build()

  val sockets: OkHttpClient = http.newBuilder()
    .readTimeout(0, TimeUnit.SECONDS)
    .pingInterval(30, TimeUnit.SECONDS)
    .build()
}
