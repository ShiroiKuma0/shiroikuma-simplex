package chat.simplex.app.automation

import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.Lifecycle
import chat.simplex.common.AppLock
import chat.simplex.common.model.ChatInfo
import chat.simplex.common.model.ChatModel
import chat.simplex.common.platform.mainActivity
import chat.simplex.common.views.helpers.ModalManager
import chat.simplex.common.views.chatlist.openChat
import chat.simplex.common.views.helpers.withLongRunningApi
import chat.simplex.common.views.onboarding.OnboardingStage
import kotlinx.coroutines.delay
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Downstream (shiroikuma): the `screen_state` automation method — which conversation is on the
 * screen, as a link that opens it again — and the opening of such a link.
 *
 * 自由作業盤 takes a screenshot and asks the app in front what it shows; the answer becomes the
 * link kept with the picture. For this app that is the conversation open in front of 白い熊:
 * `kind` = `conversation`, `title` = its name as the header shows it, `url` = [link]. **Never any
 * message text** — not a preview, not a draft, not a quote.
 *
 * It answers from what is on the screen NOW and starts nothing. The list of chats, settings, an
 * info sheet, a call screen, the lock screen or the app in the background answer
 * `ERROR:<why>`, which the caller reads as “no link”. A conversation of a hidden profile, or one
 * held incognito, answers `private` = `true` and nothing else.
 *
 * ## Threads
 * `call()` arrives on a binder thread; the Compose state is read on the main thread. The work is
 * posted there and the binder thread waits at most [TIMEOUT_MS], then answers `ERROR:busy`.
 *
 * ## The link
 * `shiroikuma-simplex://chat?user=<userId>&chat=<chatId>` — the two local database ids, nothing
 * else: no name, no address, no key. It only OPENS; it can send nothing and is token-free. It
 * arrives at MainActivity through `ACTION_VIEW`, so the app lock asks first as for any other
 * way in. A profile or conversation that is gone opens the list of chats.
 */
object ScreenState {
  const val METHOD = "screen_state"
  const val SCHEME = "shiroikuma-simplex"
  private const val HOST = "chat"
  private const val TIMEOUT_MS = 1500L

  /** Runs on the binder thread. */
  fun call(): Bundle {
    val answer = AtomicReference<Bundle>()
    val done = CountDownLatch(1)
    Handler(Looper.getMainLooper()).post {
      answer.set(runCatching { read() }.getOrElse { error(it.javaClass.simpleName) })
      done.countDown()
    }
    return try {
      if (!done.await(TIMEOUT_MS, TimeUnit.MILLISECONDS)) error("busy")
      else answer.get() ?: error("no answer")
    } catch (e: InterruptedException) {
      Thread.currentThread().interrupt()
      error("interrupted")
    }
  }

  /** Main thread. */
  private fun read(): Bundle {
    val activity = mainActivity.get()
    if (activity == null || !activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
      return error("the app is not on the screen")
    }
    val model = ChatModel
    if (AppLock.userAuthorized.value == false || AppLock.laFailed.value) return error("the app is locked")
    if (model.showCallView.value || model.activeCallViewIsVisible.value) return error("a call is on the screen")
    val chatId = model.chatId.value ?: return error("no conversation on the screen")
    if (ModalManager.end.hasModalsOpen() || ModalManager.fullscreen.hasModalsOpen()) {
      return error("no conversation on the screen")
    }
    val chat = model.getChat(chatId) ?: return error("no conversation on the screen")
    val info = chat.chatInfo
    if (info !is ChatInfo.Direct && info !is ChatInfo.Group && info !is ChatInfo.Local) {
      return error("no conversation on the screen")
    }
    val user = model.currentUser.value ?: return error("no profile")
    if (user.hidden || info.incognito) {
      return Bundle().apply {
        putString(KEY_RESULT, "OK")
        putString("private", "true")
      }
    }
    return Bundle().apply {
      putString(KEY_RESULT, "OK")
      putString("kind", "conversation")
      putString("title", info.displayName)
      putString("url", link(user.userId, chatId))
    }
  }

  fun link(userId: Long, chatId: String): String =
    Uri.Builder().scheme(SCHEME).authority(HOST)
      .appendQueryParameter("user", userId.toString())
      .appendQueryParameter("chat", chatId)
      .build().toString()

  /** True when [uri] is one of our links; it is then opened and nothing else handles it. */
  fun openIfOurs(uri: Uri?): Boolean {
    if (uri?.scheme != SCHEME) return false
    val userId = uri.getQueryParameter("user")?.toLongOrNull()
    val chatId = uri.getQueryParameter("chat")
    withLongRunningApi {
      val model = ChatModel
      // Still decrypting the database: wait for the core, as a notification tap does.
      if (model.chatRunning.value == null) {
        for (i in 0..600) {
          if (model.chatRunning.value == true || model.controller.appPrefs.onboardingStage.get() == OnboardingStage.Step1_SimpleXInfo) break
          delay(50)
        }
      }
      model.clearOverlays.value = true
      val known = model.users.firstOrNull { it.user.userId == userId && it.user.remoteHostId == null }?.user
      if (uri.host != HOST || chatId == null || known == null) {
        model.chatId.value = null
        return@withLongRunningApi
      }
      if (known.userId != model.currentUser.value?.userId) {
        // A hidden profile is not switched to by a link: it is reached only through its password.
        if (known.hidden) { model.chatId.value = null; return@withLongRunningApi }
        model.controller.showProgressIfNeeded { model.controller.changeActiveUser(null, known.userId, null) }
      }
      val info = model.getChat(chatId)?.chatInfo
      if (info is ChatInfo.Direct || info is ChatInfo.Group || info is ChatInfo.Local) {
        openChat(secondaryChatsCtx = null, rhId = null, info)
      } else {
        model.chatId.value = null
      }
    }
    return true
  }

  private const val KEY_RESULT = "result"
  private fun error(why: String) = Bundle().apply { putString(KEY_RESULT, "ERROR:$why") }
}
