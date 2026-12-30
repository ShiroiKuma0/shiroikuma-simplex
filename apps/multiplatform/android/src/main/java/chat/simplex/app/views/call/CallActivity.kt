package chat.simplex.app.views.call

import chat.simplex.common.ui.sk.Icon
import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Rect
import android.os.*
import android.util.Rational
import android.view.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.trackPipAnimationHintView
import androidx.compose.desktop.ui.tooling.preview.Preview
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import chat.simplex.app.*
import chat.simplex.app.R
import chat.simplex.app.TAG
import chat.simplex.app.model.NtfManager
import chat.simplex.app.model.NtfManager.AcceptCallAction
import chat.simplex.common.AppLock
import chat.simplex.common.helpers.applyAppLocale
import chat.simplex.common.model.*
import chat.simplex.common.model.ChatController.appPrefs
import chat.simplex.common.platform.*
import chat.simplex.common.platform.chatModel
import chat.simplex.common.ui.theme.*
import chat.simplex.common.views.call.*
import chat.simplex.common.ui.sk.painterResource as skPainter
import chat.simplex.common.views.helpers.*
import chat.simplex.res.*
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import java.lang.ref.WeakReference
import java.util.*
import chat.simplex.common.platform.chatModel as m

class CallActivity: ComponentActivity(), ServiceConnection {

  var boundService: CallService? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    applyAppLocale(appPrefs.appLanguage)
    super.onCreate(savedInstanceState)
    callActivity = WeakReference(this)
    when (intent?.action) {
      AcceptCallAction -> {
        val remoteHostId = intent.getLongExtra("remoteHostId", -1).takeIf { it != -1L }
        val chatId = intent.getStringExtra("chatId")
        val invitation = (m.callInvitations.values + m.activeCallInvitation.value).lastOrNull {
          it?.remoteHostId == remoteHostId && it?.contact?.id == chatId
        }
        if (invitation != null) {
          m.callManager.acceptIncomingCall(invitation = invitation)
        }
      }
    }

    setContent { CallActivityView() }

    if (isOnLockScreenNow()) {
      unlockForIncomingCall()
    }
  }

  override fun onDestroy() {
    super.onDestroy()
    (mainActivity.get() ?: this).applyAppLocale(appPrefs.appLanguage)
    if (isOnLockScreenNow()) {
      lockAfterIncomingCall()
    }
    try {
      unbindService(this)
    } catch (e: Exception) {
      Log.i(TAG, "Unable to unbind service: " + e.stackTraceToString())
    }
  }

  private fun isOnLockScreenNow() = getKeyguardManager(this).isKeyguardLocked

  fun setPipParams(video: Boolean, sourceRectHint: Rect? = null, viewRatio: Rational? = null) {
    // By manually specifying source rect we exclude empty background while toggling PiP
    val builder = PictureInPictureParams.Builder()
      // that's limitation of Android. Otherwise, may crash on devices like Z Fold 3
        .setAspectRatio(viewRatio?.coerceIn(Rational(100, 239)..Rational(239, 100)))
        .setSourceRectHint(sourceRectHint)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      builder.setAutoEnterEnabled(video)
    }
    setPictureInPictureParams(builder.build())
  }

  override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
    super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
    m.activeCallViewIsCollapsed.value = isInPictureInPictureMode
    val layoutType = if (!isInPictureInPictureMode) {
      LayoutType.Default
    } else {
      LayoutType.RemoteVideo
    }
    m.callCommand.add(WCallCommand.Layout(layoutType))
  }

  private fun hasGrantedPermissions(): Boolean {
    val grantedAudio = ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val grantedCamera = !callHasVideo() || ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    return grantedAudio && grantedCamera
  }

  @Deprecated("Was deprecated in OS")
  override fun onBackPressed() {
    if (isOnLockScreenNow()) {
      super.onBackPressed()
    } else if (!hasGrantedPermissions() && !callHasVideo()) {
      val call = m.activeCall.value
      if (call != null) {
        withBGApi { chatModel.callManager.endCall(call) }
      }
    } else {
      m.activeCallViewIsCollapsed.value = true
    }
  }

  override fun onPictureInPictureRequested(): Boolean {
    Log.d(TAG, "Requested picture-in-picture from the system")
    return super.onPictureInPictureRequested()
  }

  override fun onUserLeaveHint() {
    super.onUserLeaveHint()
    // On Android 12+ PiP is enabled automatically when a user hides the app
    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.R && callHasVideo() && platform.androidPictureInPictureAllowed()) {
      enterPictureInPictureMode()
    }
  }

  override fun onResume() {
    super.onResume()
    m.activeCallViewIsCollapsed.value = false
  }

  private fun unlockForIncomingCall() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      setShowWhenLocked(true)
      setTurnScreenOn(true)
    } else {
      window.addFlags(activityFlags)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      getKeyguardManager(this).requestDismissKeyguard(this, null)
    }
  }

  private fun lockAfterIncomingCall() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      setShowWhenLocked(false)
      setTurnScreenOn(false)
    } else {
      window.clearFlags(activityFlags)
    }
  }

  fun startServiceAndBind() {
    /**
     * On Android 12 there is a bug that prevents starting activity after pressing back button
     * (the error says that it denies to start activity in background).
     * Workaround is to bind to a service
     * */
    bindService(CallService.startService(), this, 0)
  }

  override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
    boundService = (service as CallService.CallServiceBinder).getService()
  }

  override fun onServiceDisconnected(name: ComponentName?) {
    boundService = null
  }

  companion object {
    const val activityFlags = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON
  }
}

fun getKeyguardManager(context: Context): KeyguardManager =
  context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager

private fun callHasVideo() = m.activeCall.value?.hasVideo == true || m.activeCallInvitation.value?.callType?.media == CallMediaType.Video

@Composable
fun CallActivityView() {
  val switchingCall = m.switchingCall.value
  val invitation = m.activeCallInvitation.value
  val call = remember { m.activeCall }.value
  val showCallView = m.showCallView.value
  val activity = LocalContext.current as CallActivity
  LaunchedEffect(Unit) {
    snapshotFlow { m.activeCallViewIsCollapsed.value }
      .collect { collapsed ->
        when {
          collapsed -> {
            if (!platform.androidPictureInPictureAllowed() || !callHasVideo()) {
              activity.moveTaskToBack(true)
              activity.startActivity(Intent(activity, MainActivity::class.java))
            } else if (!activity.isInPictureInPictureMode && activity.lifecycle.currentState == Lifecycle.State.RESUMED) {
              // User pressed back button, show MainActivity
              activity.startActivity(Intent(activity, MainActivity::class.java))
              activity.enterPictureInPictureMode()
            }
          }
          callHasVideo() && !platform.androidPictureInPictureAllowed() -> {
            // PiP disabled by user
            platform.androidStartCallActivity(false)
          }
          activity.isInPictureInPictureMode -> {
            platform.androidStartCallActivity(false)
          }
        }
      }
  }
  SimpleXTheme {
    var prevCall by remember { mutableStateOf(call) }
    KeyChangeEffect(m.activeCall.value, remember { appPrefs.appLanguage.state }.value) {
      if (m.activeCall.value != null) {
        prevCall = m.activeCall.value
        activity.boundService?.updateNotification()
      }
    }
    Box(Modifier.background(SkScrim)) {
      if (call != null) {
        val permissionsState = rememberMultiplePermissionsState(
          permissions = if (callHasVideo()) {
            listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
          } else {
            listOf(Manifest.permission.RECORD_AUDIO)
          }
        )
        // callState == connected is needed in a situation when a peer enabled camera in audio call while a user didn't grant camera permission yet,
        // so no need to hide active call view in this case
        if (permissionsState.allPermissionsGranted || call.callState == CallState.Connected) {
          ActiveCallView()
          LaunchedEffect(Unit) {
            activity.startServiceAndBind()
          }
        }
        if ((!permissionsState.allPermissionsGranted && call.callState != CallState.Connected) || call.wantsToEnableCamera) {
          CallPermissionsView(remember { m.activeCallViewIsCollapsed }.value, callHasVideo() || call.wantsToEnableCamera) {
            withBGApi { chatModel.callManager.endCall(call) }
          }
          val cameraAndMicPermissions = rememberMultiplePermissionsState(permissions = listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
          DisposableEffect(cameraAndMicPermissions.allPermissionsGranted) {
            onDispose {
              if (call.wantsToEnableCamera && cameraAndMicPermissions.allPermissionsGranted) {
                val activeCall = chatModel.activeCall.value
                if (activeCall != null && activeCall.contact.apiId == call.contact.apiId) {
                  chatModel.activeCall.value = activeCall.copy(wantsToEnableCamera = false)
                  chatModel.callCommand.add(WCallCommand.Media(CallMediaSource.Camera, enable = true))
                }
              }
            }
          }
        }
        val view = LocalView.current
        if (callHasVideo()) {
          val scope = rememberCoroutineScope()
          LaunchedEffect(Unit) {
            scope.launch {
              activity.setPipParams(callHasVideo(), viewRatio = Rational(view.width, view.height))
              activity.trackPipAnimationHintView(view)
            }
          }
        }
      } else if (prevCall != null) {
        prevCall?.let { ActiveCallOverlayDisabled(it) }
      }
      if (invitation != null) {
        if (call == null) {
          Surface(
            Modifier
              .fillMaxSize(),
            color = MaterialTheme.colors.background,
            contentColor = LocalContentColor.current
          ) {
            IncomingCallLockScreenAlert(invitation, m)
          }
        } else {
          IncomingCallAlertView(invitation, m)
        }
      }
    }
    if (!m.activeCallViewIsCollapsed.value) {
      AlertManager.shared.showInView()
    }
  }
  LaunchedEffect(invitation, call, switchingCall, showCallView) {
    if (!switchingCall && invitation == null && (!showCallView || call == null)) {
      Log.d(TAG, "CallActivityView: finishing activity")
      activity.finish()
    }
  }
}

/**
* Related to lockscreen
* */

@Composable
fun IncomingCallLockScreenAlert(invitation: RcvCallInvitation, chatModel: ChatModel) {
  val cm = chatModel.callManager
  val callOnLockScreen by remember { mutableStateOf(chatModel.controller.appPrefs.callOnLockScreen.get()) }
  val context = LocalContext.current
  DisposableEffect(Unit) {
    onDispose {
      // Cancel notification whatever happens next since otherwise sound from notification and from inside the app can co-exist
      ntfManager.cancelCallNotification()
    }
  }
  IncomingCallLockScreenAlertLayout(
    invitation,
    callOnLockScreen,
    chatModel,
    rejectCall = { cm.endCall(invitation = invitation) },
    ignoreCall = {
      chatModel.activeCallInvitation.value = null
      ntfManager.cancelCallNotification()
    },
    acceptCall = {
      AppLock.recheckAuthState()
      cm.acceptIncomingCall(invitation = invitation)
    },
    silence = {
      ntfManager.cancelCallNotification()
      SoundPlayer.stop()
    },
    openApp = {
      val intent = Intent(context, MainActivity::class.java)
        .setAction(NtfManager.OpenChatAction)
        .putExtra("userId", invitation.user.userId)
        .putExtra("chatId", invitation.contact.id)
      context.startActivity(intent)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        getKeyguardManager(context).requestDismissKeyguard((context as Activity), null)
      }
      (context as Activity).finish()
    }
  )
}

// downstream (shiroikuma): the ringing call as the poster (common views/call/SkCallScreen.kt).
// Ringing: Silence, Message, On speaker; beneath them Decline (left, red) and Answer (right,
// green), by a tap. SimpleX cannot block a contact, so Block is left out. Upstream's privacy
// settings stay as they were: with “Show” on the lock screen (the default) the caller is not
// named until the app is opened, and a hidden notification preview hides name and picture.
@Composable
fun IncomingCallLockScreenAlertLayout(
  invitation: RcvCallInvitation,
  callOnLockScreen: CallOnLockScreen?,
  chatModel: ChatModel,
  rejectCall: () -> Unit,
  ignoreCall: () -> Unit,
  acceptCall: () -> Unit,
  silence: () -> Unit = {},
  openApp: () -> Unit
) {
  val ringing = stringResource(if (invitation.callType.media == CallMediaType.Video) MR.strings.sk_call_ringing_video else MR.strings.sk_call_ringing)
  val profile = invitation.user.takeIf { chatModel.users.size > 1 && !it.hidden }?.displayName
  if (callOnLockScreen == CallOnLockScreen.ACCEPT) {
    val hidden = chatModel.controller.appPrefs.notificationPreviewMode.get() == NotificationPreviewMode.HIDDEN.name
    val image = if (hidden) null else invitation.contact.profile.image
    val poster = rememberSkPoster(image)
    var silenced by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(skCallGround())) {
      SkCallScreenLayout(
        aspect = poster?.let { it.width.toFloat() / it.height },
        pictureHidden = false,
        picture = { fades ->
          if (poster != null) SkPoster(poster, fades)
          else SkStandIn(image, if (hidden) MR.images.ic_account_circle_filled else invitation.contact.chatIconName)
        },
        text = {
          SkCallText(if (hidden) stringResource(MR.strings.sk_call_somebody) else invitation.contact.chatViewName, profile, ringing)
        },
        controls = {
          Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = DEFAULT_PADDING), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.Center) {
              SkCallButton(skPainter(MR.images.ic_notifications_off), stringResource(MR.strings.sk_call_silence), SkCallSize.small, on = silenced) {
                silence()
                silenced = true
              }
              SkCallButton(skPainter(MR.images.ic_chat), stringResource(MR.strings.sk_call_message), SkCallSize.small) {
                rejectCall()
                openApp()
              }
              SkCallButton(skPainter(MR.images.ic_volume_up), stringResource(MR.strings.sk_call_on_speaker), SkCallSize.small) {
                SkAnswerOnSpeaker.wanted = true
                acceptCall()
              }
            }
            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth().widthIn(max = 420.dp).padding(horizontal = 28.dp), horizontalArrangement = Arrangement.SpaceBetween) {
              SkCallButton(
                skPainter(MR.images.ic_call_end_filled), stringResource(MR.strings.sk_call_decline), SkCallSize.decision,
                fill = skRole(SkRole.CALL_HANGUP), iconTint = skRole(SkRole.CALL_HANDSET), onClick = rejectCall
              )
              SkCallButton(
                skPainter(MR.images.ic_call_filled), stringResource(MR.strings.sk_call_answer), SkCallSize.decision,
                fill = skRole(SkRole.CALL_ANSWER), iconTint = skRole(SkRole.CALL_HANDSET), onClick = acceptCall
              )
            }
          }
        }
      )
    }
  } else if (callOnLockScreen == CallOnLockScreen.SHOW) {
    Column(
      Modifier.fillMaxSize().background(skCallGround()).padding(30.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Spacer(Modifier.fillMaxHeight().weight(1f))
      Text(ringing, color = skRole(SkRole.CALL_STATUS), fontSize = 22.sp)
      SkOriginLine(24f)
      Spacer(Modifier.height(DEFAULT_PADDING))
      Text(stringResource(MR.strings.open_simplex_chat_to_accept_call), textAlign = TextAlign.Center, lineHeight = 22.sp, color = skRole(SkRole.CALL_NAME))
      Text(stringResource(MR.strings.allow_accepting_calls_from_lock_screen), textAlign = TextAlign.Center, style = MaterialTheme.typography.body2, lineHeight = 22.sp, color = skRole(SkRole.CALL_PROFILE))
      Spacer(Modifier.fillMaxHeight().weight(1f))
      SimpleButton(text = stringResource(MR.strings.open_verb), icon = painterResource(R.drawable.ic_check_filled), click = openApp)
    }
  }
}

@Composable
private fun SimpleXLogo() {
  Image(
    painter = painterResource(if (isInDarkTheme()) R.drawable.logo_light else R.drawable.logo),
    contentDescription = stringResource(MR.strings.image_descr_simplex_logo),
    modifier = Modifier
      .padding(vertical = DEFAULT_PADDING)
      .fillMaxWidth(0.80f)
  )
}

@Composable
private fun LockScreenCallButton(text: String, icon: Painter, color: Color, action: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = Color.Transparent,
    contentColor = LocalContentColor.current
  ) {
    Column(
      Modifier
        .defaultMinSize(minWidth = 50.dp)
        .padding(4.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      IconButton(action) {
        Icon(icon, text, tint = color, modifier = Modifier.scale(1.75f))
      }
      Spacer(Modifier.height(DEFAULT_PADDING))
      Text(text, style = MaterialTheme.typography.body2, color = MaterialTheme.colors.secondary)
    }
  }
}

@Preview/*(
  uiMode = Configuration.UI_MODE_NIGHT_YES,
  showBackground = true
)*/
@Composable
fun PreviewIncomingCallLockScreenAlert() {
  SimpleXTheme(true) {
    Surface(
      Modifier
        .fillMaxSize(),
      color = MaterialTheme.colors.background,
      contentColor = LocalContentColor.current
    ) {
      IncomingCallLockScreenAlertLayout(
        invitation = RcvCallInvitation(
          callUUID = "",
          remoteHostId = null,
          user = User.sampleData,
          contact = Contact.sampleData,
          callType = CallType(media = CallMediaType.Audio, capabilities = CallCapabilities(encryption = false)),
          sharedKey = null,
          callTs = Clock.System.now()
        ),
        callOnLockScreen = null,
        chatModel = SimplexApp.context.chatModel,
        rejectCall = {},
        ignoreCall = {},
        acceptCall = {},
        openApp = {},
      )
    }
  }
}
