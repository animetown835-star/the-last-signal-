package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CheckpointData
import com.example.model.EndingType
import com.example.model.GameSettings
import com.example.model.GraphicsQuality
import com.example.ui.theme.AbyssalBlack
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.BunkerSlate
import com.example.ui.theme.EmergencyCrimson
import com.example.ui.theme.MistText
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.SignalCyan

@Composable
fun PauseMenuModal(
  hasCheckpoint: Boolean,
  onResume: () -> Unit,
  onSaveCheckpoint: () -> Unit,
  onLoadCheckpoint: () -> Unit,
  onOpenSettings: () -> Unit,
  onMainMenu: () -> Unit
) {
  BackHandler(onBack = onResume)
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(AbyssalBlack.copy(alpha = 0.82f))
      .windowInsetsPadding(WindowInsets.safeDrawing),
    contentAlignment = Alignment.Center
  ) {
    Surface(
      color = BunkerSlate,
      shape = RoundedCornerShape(16.dp),
      border = BorderStroke(1.dp, BorderSteel),
      modifier = Modifier.widthIn(min = 300.dp, max = 380.dp)
    ) {
      Column(
        modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text("EXPEDITION PAUSED", style = MaterialTheme.typography.headlineMedium, color = MistText)
        Spacer(modifier = Modifier.height(2.dp))

        Button(
          onClick = onResume,
          colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = AbyssalBlack),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_resume_button")
        ) {
          Text(stringResource(R.string.action_resume), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
          onClick = onSaveCheckpoint,
          border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_save_button")
        ) {
          Text(stringResource(R.string.action_save_checkpoint), style = MaterialTheme.typography.labelLarge, color = MistText)
        }

        if (hasCheckpoint) {
          OutlinedButton(
            onClick = onLoadCheckpoint,
            border = BorderStroke(1.dp, BorderSteel),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_load_button")
          ) {
            Text(stringResource(R.string.action_load_checkpoint), style = MaterialTheme.typography.labelLarge, color = MistText)
          }
        }

        OutlinedButton(
          onClick = onOpenSettings,
          border = BorderStroke(1.dp, BorderSteel),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_settings_button")
        ) {
          Text(stringResource(R.string.action_settings), style = MaterialTheme.typography.labelLarge, color = MistText)
        }

        OutlinedButton(
          onClick = onMainMenu,
          border = BorderStroke(1.dp, EmergencyCrimson.copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_menu_button")
        ) {
          Text(stringResource(R.string.action_main_menu), style = MaterialTheme.typography.labelLarge, color = EmergencyCrimson)
        }
      }
    }
  }
}

@Composable
fun SettingsModal(
  settings: GameSettings,
  onUpdateSettings: (GameSettings) -> Unit,
  onClose: () -> Unit
) {
  BackHandler(onBack = onClose)
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(AbyssalBlack.copy(alpha = 0.88f))
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .padding(20.dp),
    contentAlignment = Alignment.Center
  ) {
    Surface(
      color = BunkerSlate,
      shape = RoundedCornerShape(16.dp),
      border = BorderStroke(1.dp, BorderSteel),
      modifier = Modifier.widthIn(max = 560.dp)
    ) {
      Column(
        modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("SYSTEM & GRAPHICS SETTINGS", style = MaterialTheme.typography.headlineMedium, color = SignalCyan)
          IconButton(onClick = onClose, modifier = Modifier.testTag("settings_close_button")) {
            Icon(Icons.Filled.Close, contentDescription = "Close Settings", tint = MistText)
          }
        }

        Text("MOBILE GRAPHICS QUALITY", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          GraphicsQuality.entries.forEach { quality ->
            FilterChip(
              selected = settings.graphicsQuality == quality,
              onClick = { onUpdateSettings(settings.copy(graphicsQuality = quality)) },
              label = { Text(quality.label, style = MaterialTheme.typography.labelSmall) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = SignalCyan.copy(alpha = 0.22f),
                selectedLabelColor = SignalCyan
              ),
              modifier = Modifier.height(48.dp)
            )
          }
        }

        Column {
          Text("LOOK SENSITIVITY (${String.format("%.1fx", settings.lookSensitivity)})", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
          Slider(
            value = settings.lookSensitivity,
            onValueChange = { onUpdateSettings(settings.copy(lookSensitivity = it)) },
            valueRange = 0.4f..2.2f,
            colors = SliderDefaults.colors(thumbColor = SignalCyan, activeTrackColor = SignalCyan)
          )
        }

        Column {
          Text("MASTER AUDIO VOLUME (${(settings.masterVolume * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
          Slider(
            value = settings.masterVolume,
            onValueChange = { onUpdateSettings(settings.copy(masterVolume = it)) },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(thumbColor = SignalCyan, activeTrackColor = SignalCyan)
          )
        }

        Column {
          Text("TOUCH CONTROLS OPACITY (${(settings.controlsOpacity * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
          Slider(
            value = settings.controlsOpacity,
            onValueChange = { onUpdateSettings(settings.copy(controlsOpacity = it)) },
            valueRange = 0.35f..1.0f,
            colors = SliderDefaults.colors(thumbColor = SignalCyan, activeTrackColor = SignalCyan)
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Invert Look Y-Axis", style = MaterialTheme.typography.bodyLarge, color = MistText)
          Switch(
            checked = settings.invertY,
            onCheckedChange = { onUpdateSettings(settings.copy(invertY = it)) }
          )
        }
      }
    }
  }
}

@Composable
fun GameOverScreen(
  checkpoint: CheckpointData,
  onReloadCheckpoint: () -> Unit,
  onMainMenu: () -> Unit
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(AbyssalBlack)
      .windowInsetsPadding(WindowInsets.safeDrawing),
    contentAlignment = Alignment.Center
  ) {
    Surface(
      color = BunkerSlate,
      shape = RoundedCornerShape(16.dp),
      border = BorderStroke(1.5.dp, EmergencyCrimson),
      modifier = Modifier.widthIn(max = 460.dp)
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Text("SIGNAL LOST", style = MaterialTheme.typography.labelSmall, color = EmergencyCrimson)
        Text("CAUGHT IN THE DARK", style = MaterialTheme.typography.displayLarge, color = MistText)
        Text(
          "The Resonant Entity overwhelmed you inside Sector 7. Keep your flashlight off when hiding behind pillars.",
          style = MaterialTheme.typography.bodyLarge,
          color = MutedSteel
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          if (checkpoint.hasSave) {
            Button(
              onClick = onReloadCheckpoint,
              colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = AbyssalBlack),
              modifier = Modifier.height(48.dp).testTag("gameover_reload_button")
            ) {
              Text("LOAD CHECKPOINT", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
          }
          OutlinedButton(
            onClick = onMainMenu,
            border = BorderStroke(1.dp, BorderSteel),
            modifier = Modifier.height(48.dp).testTag("gameover_menu_button")
          ) {
            Text("MAIN MENU", style = MaterialTheme.typography.labelLarge, color = MistText)
          }
        }
      }
    }
  }
}

@Composable
fun EndingScreen(
  ending: EndingType,
  cluesFound: Int,
  elapsedSeconds: Int,
  onMainMenu: () -> Unit
) {
  val mins = elapsedSeconds / 60
  val secs = elapsedSeconds % 60

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(AbyssalBlack)
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .padding(24.dp),
    contentAlignment = Alignment.Center
  ) {
    Surface(
      color = BunkerSlate,
      shape = RoundedCornerShape(16.dp),
      border = BorderStroke(1.5.dp, if (ending == EndingType.SILENCE_SIGNAL) SignalCyan else PhosphorAmber),
      modifier = Modifier.widthIn(max = 580.dp)
    ) {
      Column(
        modifier = Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Text(
          text = ending.subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = if (ending == EndingType.SILENCE_SIGNAL) SignalCyan else PhosphorAmber
        )
        Text(ending.title, style = MaterialTheme.typography.headlineMedium, color = MistText)
        Text(ending.epilogue, style = MaterialTheme.typography.bodyLarge, color = MistText.copy(alpha = 0.92f))

        Surface(
          color = AbyssalBlack.copy(alpha = 0.65f),
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, BorderSteel)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text("TIME SURVIVED", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
              Text(String.format("%02d:%02d", mins, secs), style = MaterialTheme.typography.titleMedium, color = SignalCyan)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text("CLUES UNCOVERED", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
              Text("$cluesFound / 4", style = MaterialTheme.typography.titleMedium, color = PhosphorAmber)
            }
          }
        }

        Button(
          onClick = onMainMenu,
          colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = AbyssalBlack),
          modifier = Modifier.align(Alignment.End).height(48.dp).testTag("ending_menu_button")
        ) {
          Text("RETURN TO MAIN MENU", style = MaterialTheme.typography.labelLarge)
        }
      }
    }
  }
}
