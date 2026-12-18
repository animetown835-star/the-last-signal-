package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.ui.theme.AbyssalBlack
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.BunkerSlate
import com.example.ui.theme.EmergencyCrimson
import com.example.ui.theme.MistText
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.SignalCyan
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private tailrec fun Context?.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}

fun attemptAutoSignIn(
  context: Context,
  credentialManager: CredentialManager,
  onAuthSuccess: () -> Unit,
  onUnauthenticated: () -> Unit,
  scope: CoroutineScope
) {
  if (Firebase.auth.currentUser != null) {
    onAuthSuccess()
    return
  }
  val activity = context.findActivity() ?: run {
    onUnauthenticated()
    return
  }
  val clientId = try {
    context.getString(R.string.default_web_client_id)
  } catch (_: Exception) {
    onUnauthenticated()
    return
  }
  val googleIdOption = GetGoogleIdOption.Builder()
    .setFilterByAuthorizedAccounts(true)
    .setServerClientId(clientId)
    .setAutoSelectEnabled(true)
    .build()
  val request = GetCredentialRequest.Builder()
    .addCredentialOption(googleIdOption)
    .build()

  scope.launch {
    try {
      val cred = credentialManager.getCredential(activity, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        onAuthSuccess()
      } else {
        onUnauthenticated()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      onUnauthenticated()
    }
  }
}

fun onGoogleSignInClicked(
  context: Context,
  credentialManager: CredentialManager,
  onAuthSuccess: () -> Unit,
  onAuthError: (String) -> Unit,
  scope: CoroutineScope,
  onAuthCancelled: () -> Unit = {}
) {
  val activity = context.findActivity() ?: run {
    onAuthError("Unable to launch Google Sign-In without an Activity context")
    return
  }
  val clientId = try {
    context.getString(R.string.default_web_client_id)
  } catch (_: Exception) {
    onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
    return
  }
  val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
  val request = GetCredentialRequest.Builder()
    .addCredentialOption(signInOption)
    .build()

  scope.launch {
    try {
      val cred = credentialManager.getCredential(activity, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        onAuthSuccess()
      } else {
        onAuthError("Unexpected credential type returned by Google Sign-In")
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
      onAuthCancelled()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e("Auth", "Google Sign-In failed", e)
      onAuthError(e.localizedMessage ?: "Google Sign-In failed")
    }
  }
}

fun signOutGoogleAccount(
  credentialManager: CredentialManager,
  scope: CoroutineScope,
  onBeforeFirebaseSignOut: () -> Unit = {},
  onSignOutComplete: () -> Unit = {}
) {
  scope.launch {
    withContext(NonCancellable) {
      onBeforeFirebaseSignOut()
      try {
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
      } catch (e: Exception) {
        Log.w("Auth", "Failed to clear credential state: ${e.message}")
      } finally {
        Firebase.auth.signOut()
        onSignOutComplete()
      }
    }
  }
}

@Composable
fun GoogleSignInButton(
  onAuthSuccess: () -> Unit,
  onAuthError: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  var isLoading by remember { mutableStateOf(false) }

  Button(
    onClick = {
      isLoading = true
      onGoogleSignInClicked(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = {
          isLoading = false
          onAuthSuccess()
        },
        onAuthError = { msg ->
          isLoading = false
          onAuthError(msg)
        },
        scope = scope,
        onAuthCancelled = { isLoading = false }
      )
    },
    enabled = !isLoading,
    colors = ButtonDefaults.buttonColors(
      containerColor = SignalCyan,
      contentColor = AbyssalBlack
    ),
    shape = RoundedCornerShape(10.dp),
    modifier = modifier
      .height(50.dp)
      .testTag("google_sign_in_button")
  ) {
    if (isLoading) {
      CircularProgressIndicator(
        modifier = Modifier.size(22.dp),
        color = AbyssalBlack,
        strokeWidth = 2.dp
      )
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = "VERIFYING CLEARANCE...",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold
      )
    } else {
      Icon(
        imageVector = Icons.Filled.Lock,
        contentDescription = null,
        modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "SIGN IN WITH GOOGLE",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold
      )
    }
  }
}

@Composable
fun AuthScreen(
  onAuthSuccess: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  var checkingSession by remember { mutableStateOf(true) }
  var authError by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(Unit) {
    attemptAutoSignIn(
      context = context,
      credentialManager = credentialManager,
      onAuthSuccess = {
        checkingSession = false
        onAuthSuccess()
      },
      onUnauthenticated = {
        checkingSession = false
      },
      scope = scope
    )
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(AbyssalBlack)
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_title_forest_1797578389558),
      contentDescription = "Sector 7 abandoned forest research station",
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize()
    )

    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.radialGradient(
            colors = listOf(
              AbyssalBlack.copy(alpha = 0.78f),
              AbyssalBlack.copy(alpha = 0.94f)
            )
          )
        )
    )

    Box(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(24.dp),
      contentAlignment = Alignment.Center
    ) {
      Surface(
        color = BunkerSlate.copy(alpha = 0.92f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, BorderSteel),
        modifier = Modifier.widthIn(min = 320.dp, max = 500.dp)
      ) {
        Column(
          modifier = Modifier
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Filled.Radio,
              contentDescription = null,
              tint = SignalCyan,
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = stringResource(R.string.game_subtitle),
              style = MaterialTheme.typography.labelSmall,
              color = SignalCyan
            )
          }

          Text(
            text = "THE LAST SIGNAL",
            style = MaterialTheme.typography.displayLarge,
            color = MistText
          )

          Text(
            text = "Sign in with Google to verify operative clearance and synchronize your Sector 7 checkpoints and expedition archives across devices.",
            style = MaterialTheme.typography.bodyMedium,
            color = MutedSteel
          )

          Surface(
            color = AbyssalBlack.copy(alpha = 0.65f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, BorderSteel.copy(alpha = 0.7f))
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(
                imageVector = Icons.Filled.CloudDone,
                contentDescription = null,
                tint = SignalCyan,
                modifier = Modifier.size(20.dp)
              )
              Text(
                text = "Cloud checkpoints, discovered files, and unlocked endings stay backed up privately to your account.",
                style = MaterialTheme.typography.bodyMedium,
                color = MistText.copy(alpha = 0.9f)
              )
            }
          }

          if (authError != null) {
            Surface(
              color = EmergencyCrimson.copy(alpha = 0.16f),
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, EmergencyCrimson.copy(alpha = 0.7f))
            ) {
              Text(
                text = authError!!,
                style = MaterialTheme.typography.bodyMedium,
                color = EmergencyCrimson,
                modifier = Modifier.padding(10.dp)
              )
            }
          }

          if (checkingSession) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(vertical = 8.dp)
            ) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = SignalCyan,
                strokeWidth = 2.dp
              )
              Text(
                text = "Checking saved operative credentials...",
                style = MaterialTheme.typography.bodyMedium,
                color = SignalCyan
              )
            }
          }

          GoogleSignInButton(
            onAuthSuccess = {
              authError = null
              onAuthSuccess()
            },
            onAuthError = { msg ->
              authError = msg
            },
            modifier = Modifier.fillMaxWidth()
          )
        }
      }
    }
  }
}
