package com.example

import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.data.CloudProgressRepository
import com.example.engine.HorrorRenderer
import com.example.model.EndingType
import com.example.model.GameScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ControlsGuideModal
import com.example.ui.screens.DocumentReaderModal
import com.example.ui.screens.EndingScreen
import com.example.ui.screens.GameHudOverlay
import com.example.ui.screens.GameOverScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.KeypadModal
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.PauseMenuModal
import com.example.ui.screens.RadioDecoderModal
import com.example.ui.screens.SettingsModal
import com.example.ui.screens.SignalCoreChoiceModal
import com.example.ui.screens.signOutGoogleAccount
import com.example.ui.theme.MyApplicationTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class MainActivity : ComponentActivity() {

  private val viewModel: GameViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    hideSystemBars()

    setContent {
      MyApplicationTheme {
        AppNavigation(gameViewModel = viewModel)
      }
    }
  }

  override fun onResume() {
    super.onResume()
    viewModel.audioEngine.start()
  }

  override fun onPause() {
    super.onPause()
    val state = viewModel.hudState.value
    if (state.screen == GameScreen.PLAYING && !state.isPaused) {
      viewModel.gameController.setPaused(true)
    }
    viewModel.audioEngine.stop()
  }

  private fun hideSystemBars() {
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.systemBars())
  }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { auth ->
    trySend(auth.currentUser)
  }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun AppNavigation(
  gameViewModel: GameViewModel,
  auth: FirebaseAuth = Firebase.auth
) {
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  val user = currentUser

  if (user == null) {
    AuthScreen(onAuthSuccess = { })
  } else {
    val uid = user.uid
    key(uid) {
      val cloudViewModel: CloudProgressViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
          initializer {
            val app = checkNotNull(this[APPLICATION_KEY]) {
              "APPLICATION_KEY missing from CreationExtras"
            }
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            CloudProgressViewModel(
              repository = CloudProgressRepository(db),
              currentUserId = uid
            )
          }
        }
      )

      TheLastSignalApp(
        viewModel = gameViewModel,
        cloudViewModel = cloudViewModel,
        userDisplayName = user.displayName,
        userEmail = user.email
      )
    }
  }
}

@Composable
fun TheLastSignalApp(
  viewModel: GameViewModel,
  cloudViewModel: CloudProgressViewModel,
  userDisplayName: String?,
  userEmail: String?
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val hud by viewModel.hudState.collectAsStateWithLifecycle()
  val signalAiState by viewModel.signalAiState.collectAsStateWithLifecycle()
  val settings by viewModel.settingsState.collectAsStateWithLifecycle()
  val localCheckpoint by viewModel.checkpointState.collectAsStateWithLifecycle()
  val cloudCheckpointState by cloudViewModel.cloudCheckpointState.collectAsStateWithLifecycle()
  val expeditionsState by cloudViewModel.expeditionsState.collectAsStateWithLifecycle()
  val controller = viewModel.gameController

  val cloudCheckpoint = (cloudCheckpointState as? CloudUiState.Success)?.data?.toCheckpointData()
  val effectiveCheckpoint = when {
    cloudCheckpoint != null && cloudCheckpoint.hasSave &&
      (!localCheckpoint.hasSave || cloudCheckpoint.elapsedSeconds >= localCheckpoint.elapsedSeconds) -> cloudCheckpoint
    localCheckpoint.hasSave -> localCheckpoint
    cloudCheckpoint != null && cloudCheckpoint.hasSave -> cloudCheckpoint
    else -> localCheckpoint
  }

  DisposableEffect(viewModel, cloudViewModel) {
    viewModel.onCheckpointSaved = { cp ->
      cloudViewModel.syncCheckpoint(cp)
    }
    onDispose {
      viewModel.onCheckpointSaved = null
    }
  }

  LaunchedEffect(cloudCheckpoint) {
    if (cloudCheckpoint != null && cloudCheckpoint.hasSave) {
      viewModel.cacheCloudCheckpoint(cloudCheckpoint)
    }
  }

  var keyW by remember { mutableStateOf(false) }
  var keyS by remember { mutableStateOf(false) }
  var keyA by remember { mutableStateOf(false) }
  var keyD by remember { mutableStateOf(false) }

  fun syncKeyboardMove() {
    val x = (if (keyD) 1f else 0f) - (if (keyA) 1f else 0f)
    val y = (if (keyW) 1f else 0f) - (if (keyS) 1f else 0f)
    controller.moveInputX = x
    controller.moveInputY = y
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .onPreviewKeyEvent { event ->
        if (hud.screen != GameScreen.PLAYING) return@onPreviewKeyEvent false
        val down = event.type == KeyEventType.KeyDown
        val up = event.type == KeyEventType.KeyUp
        when (event.key) {
          Key.W -> { if (down) keyW = true else if (up) keyW = false; syncKeyboardMove(); true }
          Key.S -> { if (down) keyS = true else if (up) keyS = false; syncKeyboardMove(); true }
          Key.A -> { if (down) keyA = true else if (up) keyA = false; syncKeyboardMove(); true }
          Key.D -> { if (down) keyD = true else if (up) keyD = false; syncKeyboardMove(); true }
          Key.ShiftLeft, Key.ShiftRight -> {
            if (down) controller.sprintHeld = true else if (up) controller.sprintHeld = false
            true
          }
          Key.Spacebar -> { if (down) controller.requestJump(); true }
          Key.C -> { if (down) controller.toggleCrouch(); true }
          Key.F -> { if (down) controller.toggleFlashlight(); true }
          Key.E -> { if (down) controller.interact(); true }
          Key.I -> { if (down) controller.setShowInventory(!hud.showInventory); true }
          Key.Escape -> {
            if (down && event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
              controller.setPaused(!hud.isPaused)
            }
            true
          }
          else -> false
        }
      }
  ) {
    when (hud.screen) {
      GameScreen.MAIN_MENU -> {
        MainMenuScreen(
          settings = settings,
          checkpoint = effectiveCheckpoint,
          userDisplayName = userDisplayName,
          userEmail = userEmail,
          cloudCheckpointState = cloudCheckpointState,
          expeditionsState = expeditionsState,
          onStartNewGame = { diff -> viewModel.startNewGame(diff) },
          onContinueCheckpoint = { viewModel.continueFromCheckpoint(cloudCheckpoint) },
          onDeleteExpedition = { expId -> cloudViewModel.deleteExpedition(expId) },
          onSignOut = {
            signOutGoogleAccount(
              credentialManager = credentialManager,
              scope = scope,
              onBeforeFirebaseSignOut = {
                viewModel.onCheckpointSaved = null
                controller.returnToMainMenu()
              }
            )
          },
          onOpenSettings = { controller.setShowSettings(true) },
          onOpenControlsGuide = { controller.setShowControlsGuide(true) }
        )
      }

      GameScreen.PLAYING -> {
        HorrorGlViewport(
          controller = controller,
          renderScale = settings.graphicsQuality.renderScale,
          isPaused = hud.isPaused
        )

        GameHudOverlay(
          hud = hud,
          controlsOpacity = settings.controlsOpacity,
          onMoveInput = { x, y ->
            controller.moveInputX = x
            controller.moveInputY = y
          },
          onLookDelta = { dx, dy -> controller.addLookDelta(dx, dy) },
          onToggleFlashlight = { controller.toggleFlashlight() },
          onToggleCrouch = { controller.toggleCrouch() },
          onToggleSprint = { controller.toggleSprint() },
          onJump = { controller.requestJump() },
          onInteract = { controller.interact() },
          onOpenRadioDecoder = { controller.setShowRadioDecoder(true) },
          onOpenInventory = { controller.setShowInventory(true) },
          onPause = { controller.setPaused(true) }
        )

        if (hud.showRadioDecoder) {
          RadioDecoderModal(
            aiState = signalAiState,
            zoneName = hud.zoneName,
            onAskDecoder = { viewModel.askRadioDecoder(it) },
            onClose = { controller.setShowRadioDecoder(false) }
          )
        } else if (hud.showInventory) {
          InventoryScreen(
            batteryPercent = hud.batteryPercent,
            items = hud.inventoryItems,
            clues = hud.discoveredClues,
            onUseBattery = { controller.useBatteryFromInventory() },
            onClose = { controller.setShowInventory(false) }
          )
        } else if (hud.showKeypadForDoorId != null) {
          KeypadModal(
            onSubmitCode = { code -> viewModel.submitKeypadCode(code) },
            onClose = { controller.closeKeypad() }
          )
        } else if (hud.activeDocumentModal != null) {
          DocumentReaderModal(
            doc = hud.activeDocumentModal!!,
            onClose = { controller.closeDocumentModal() }
          )
        } else if (hud.showSignalChoiceModal) {
          SignalCoreChoiceModal(
            onChooseEnding = { ending ->
              cloudViewModel.recordExpedition(
                ending = ending,
                difficulty = settings.difficulty,
                cluesFound = hud.discoveredClues.size,
                elapsedSeconds = hud.elapsedSeconds
              )
              viewModel.triggerEnding(ending)
            }
          )
        } else if (hud.isPaused && !hud.showSettings) {
          PauseMenuModal(
            hasCheckpoint = effectiveCheckpoint.hasSave,
            onResume = { controller.setPaused(false) },
            onSaveCheckpoint = { controller.saveManualCheckpoint() },
            onLoadCheckpoint = { viewModel.continueFromCheckpoint(cloudCheckpoint) },
            onOpenSettings = { controller.setShowSettings(true) },
            onMainMenu = { controller.returnToMainMenu() }
          )
        }
      }

      GameScreen.GAME_OVER -> {
        GameOverScreen(
          checkpoint = effectiveCheckpoint,
          onReloadCheckpoint = { viewModel.continueFromCheckpoint(cloudCheckpoint) },
          onMainMenu = { controller.returnToMainMenu() }
        )
      }

      GameScreen.ENDING -> {
        EndingScreen(
          ending = hud.endingType ?: EndingType.SILENCE_SIGNAL,
          cluesFound = hud.discoveredClues.size,
          elapsedSeconds = hud.elapsedSeconds,
          onMainMenu = { controller.returnToMainMenu() }
        )
      }
    }

    if (hud.showSettings) {
      SettingsModal(
        settings = settings,
        onUpdateSettings = { viewModel.updateSettings(it) },
        onClose = { controller.setShowSettings(false) }
      )
    }

    if (hud.showControlsGuide) {
      ControlsGuideModal(onClose = { controller.setShowControlsGuide(false) })
    }
  }
}

@Composable
private fun HorrorGlViewport(
  controller: com.example.engine.GameController,
  renderScale: Float,
  isPaused: Boolean
) {
  val context = LocalContext.current
  val glView = remember(context) {
    GLSurfaceView(context).apply {
      setEGLContextClientVersion(3)
      setRenderer(HorrorRenderer(controller))
      renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
    }
  }
  val appliedScale = remember { floatArrayOf(-1f) }

  DisposableEffect(glView, isPaused) {
    glView.onResume()
    onDispose {
      glView.onPause()
    }
  }

  AndroidView(
    factory = { glView },
    update = { view ->
      view.renderMode = if (isPaused) {
        GLSurfaceView.RENDERMODE_WHEN_DIRTY
      } else {
        GLSurfaceView.RENDERMODE_CONTINUOUSLY
      }
      if (appliedScale[0] != renderScale) {
        appliedScale[0] = renderScale
        if (renderScale >= 0.99f) {
          view.holder.setSizeFromLayout()
        } else {
          val metrics = view.resources.displayMetrics
          val targetW = (metrics.widthPixels * renderScale).toInt().coerceAtLeast(320)
          val targetH = (metrics.heightPixels * renderScale).toInt().coerceAtLeast(240)
          view.holder.setFixedSize(targetW, targetH)
        }
      }
    },
    modifier = Modifier.fillMaxSize()
  )
}
