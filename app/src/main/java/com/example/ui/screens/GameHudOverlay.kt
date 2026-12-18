package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.EnemyAiState
import com.example.model.HudState
import com.example.ui.theme.AbyssalBlack
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.BunkerSlate
import com.example.ui.theme.EmergencyCrimson
import com.example.ui.theme.MistText
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.SignalCyan
import kotlin.math.hypot

@Composable
fun GameHudOverlay(
  hud: HudState,
  controlsOpacity: Float,
  onMoveInput: (Float, Float) -> Unit,
  onLookDelta: (Float, Float) -> Unit,
  onToggleFlashlight: () -> Unit,
  onToggleCrouch: () -> Unit,
  onToggleSprint: () -> Unit,
  onJump: () -> Unit,
  onInteract: () -> Unit,
  onOpenRadioDecoder: () -> Unit,
  onOpenInventory: () -> Unit,
  onPause: () -> Unit
) {
  Box(modifier = Modifier.fillMaxSize()) {
    // 1. Danger crimson / static vignette around screen edges
    if (hud.dangerIntensity > 0.05f) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.radialGradient(
              colors = listOf(
                Color.Transparent,
                EmergencyCrimson.copy(alpha = (hud.dangerIntensity * 0.48f).coerceAtMost(0.55f))
              )
            )
          )
      )
    }

    // 2. Touch Look Zone (Right half of screen, behind HUD buttons)
    Row(modifier = Modifier.fillMaxSize()) {
      Spacer(modifier = Modifier.weight(0.42f).fillMaxHeight())
      Box(
        modifier = Modifier
          .weight(0.58f)
          .fillMaxHeight()
          .pointerInput(Unit) {
            detectDragGestures { change, dragAmount ->
              change.consume()
              onLookDelta(dragAmount.x, dragAmount.y)
            }
          }
      )
    }

    // 3. Center Crosshair & Raycast Interaction Prompt
    Box(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.Center
    ) {
      val hasTarget = hud.interactionPrompt != null
      Box(
        modifier = Modifier
          .size(if (hasTarget) 10.dp else 6.dp)
          .background(
            color = if (hasTarget) SignalCyan else MistText.copy(alpha = 0.7f),
            shape = CircleShape
          )
          .border(
            width = 1.dp,
            color = AbyssalBlack.copy(alpha = 0.8f),
            shape = CircleShape
          )
      )

      if (hasTarget) {
        Surface(
          color = BunkerSlate.copy(alpha = 0.86f),
          shape = RoundedCornerShape(8.dp),
          border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.7f)),
          modifier = Modifier
            .padding(top = 74.dp)
            .clickable(onClick = onInteract)
            .testTag("crosshair_interact_prompt")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(Icons.Filled.TouchApp, contentDescription = null, tint = SignalCyan, modifier = Modifier.size(16.dp))
            Text(
              text = hud.interactionPrompt ?: "",
              style = MaterialTheme.typography.labelLarge,
              color = MistText
            )
          }
        }
      }
    }

    // 4. Safe-area HUD Chrome + Virtual Controls
    Box(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
      // Top Left: Zone & Mission Objective + Enemy Stealth Alert
      Column(
        modifier = Modifier
          .align(Alignment.TopStart)
          .widthIn(max = 320.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Surface(
          color = BunkerSlate.copy(alpha = 0.76f),
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, BorderSteel.copy(alpha = 0.6f))
        ) {
          Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Text(
                text = hud.zoneName,
                style = MaterialTheme.typography.labelSmall,
                color = SignalCyan
              )
              if (hud.enemyState == EnemyAiState.CHASE || hud.enemyState == EnemyAiState.DETECTION) {
                Text(
                  text = "• DETECTED",
                  style = MaterialTheme.typography.labelSmall,
                  color = EmergencyCrimson
                )
              }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = hud.missionObjective,
              style = MaterialTheme.typography.bodyMedium,
              color = MistText
            )
          }
        }

        AnimatedVisibility(
          visible = hud.radioBannerText != null,
          enter = fadeIn(),
          exit = fadeOut()
        ) {
          Surface(
            color = AbyssalBlack.copy(alpha = 0.88f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, PhosphorAmber.copy(alpha = 0.7f))
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(Icons.Filled.Radio, contentDescription = null, tint = PhosphorAmber, modifier = Modifier.size(18.dp))
              Column {
                Text(hud.radioBannerTitle ?: "RADIO", style = MaterialTheme.typography.labelSmall, color = PhosphorAmber)
                Text(hud.radioBannerText ?: "", style = MaterialTheme.typography.bodyMedium, color = MistText)
              }
            }
          }
        }
      }

      // Top Right: Battery Gauge, Stealth Badge, Inventory, Pause
      Row(
        modifier = Modifier.align(Alignment.TopEnd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        if (hud.isCrouching) {
          Surface(
            color = SignalCyan.copy(alpha = 0.2f),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, SignalCyan)
          ) {
            Text(
              text = if (hud.isCrouchBlockedAbove) "LOW CEILING" else "CROUCHED",
              style = MaterialTheme.typography.labelSmall,
              color = SignalCyan,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
          }
        }

        Surface(
          color = BunkerSlate.copy(alpha = 0.82f),
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(
            1.dp,
            if (hud.batteryPercent <= 20f) EmergencyCrimson else BorderSteel.copy(alpha = 0.7f)
          )
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Filled.BatteryChargingFull,
              contentDescription = "Flashlight battery",
              tint = when {
                hud.batteryPercent <= 20f -> EmergencyCrimson
                hud.batteryPercent <= 45f -> PhosphorAmber
                else -> SignalCyan
              },
              modifier = Modifier.size(18.dp)
            )
            Column {
              Text(
                text = "${stringResource(R.string.hud_battery_label)} ${hud.batteryPercent.toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MistText
              )
              Spacer(modifier = Modifier.height(3.dp))
              LinearProgressIndicator(
                progress = { (hud.batteryPercent / 100f).coerceIn(0f, 1f) },
                color = when {
                  hud.batteryPercent <= 20f -> EmergencyCrimson
                  hud.batteryPercent <= 45f -> PhosphorAmber
                  else -> SignalCyan
                },
                trackColor = AbyssalBlack,
                modifier = Modifier
                  .width(64.dp)
                  .height(5.dp)
              )
            }
          }
        }

        Surface(
          color = BunkerSlate.copy(alpha = 0.85f),
          shape = CircleShape,
          border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.7f))
        ) {
          IconButton(
            onClick = onOpenRadioDecoder,
            modifier = Modifier.testTag("hud_radio_decoder_button")
          ) {
            Icon(Icons.Filled.Radio, contentDescription = "Open AI Radio Decoder", tint = SignalCyan)
          }
        }

        Surface(
          color = BunkerSlate.copy(alpha = 0.85f),
          shape = CircleShape,
          border = BorderStroke(1.dp, BorderSteel)
        ) {
          IconButton(
            onClick = onOpenInventory,
            modifier = Modifier.testTag("hud_inventory_button")
          ) {
            Icon(Icons.Filled.Backpack, contentDescription = "Open Inventory", tint = MistText)
          }
        }

        Surface(
          color = BunkerSlate.copy(alpha = 0.85f),
          shape = CircleShape,
          border = BorderStroke(1.dp, BorderSteel)
        ) {
          IconButton(
            onClick = onPause,
            modifier = Modifier.testTag("hud_pause_button")
          ) {
            Icon(Icons.Filled.Pause, contentDescription = "Pause Game", tint = MistText)
          }
        }
      }

      // Toast Notification near top center
      AnimatedVisibility(
        visible = hud.statusToast != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 56.dp)
      ) {
        Surface(
          color = AbyssalBlack.copy(alpha = 0.9f),
          shape = RoundedCornerShape(8.dp),
          border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.6f))
        ) {
          Text(
            text = hud.statusToast ?: "",
            style = MaterialTheme.typography.labelLarge,
            color = SignalCyan,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
          )
        }
      }

      // Bottom Left: Virtual Analog Joystick
      VirtualJoystick(
        opacity = controlsOpacity,
        onVectorChange = onMoveInput,
        modifier = Modifier
          .align(Alignment.BottomStart)
          .padding(start = 8.dp, bottom = 8.dp)
          .testTag("virtual_joystick")
      )

      // Bottom Right: Touch Action Cluster (all >= 48dp touch targets)
      Column(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .alpha(controlsOpacity.coerceIn(0.35f, 1f)),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        if (hud.interactionPrompt != null) {
          Button(
            onClick = onInteract,
            colors = ButtonDefaults.buttonColors(
              containerColor = SignalCyan,
              contentColor = AbyssalBlack
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .height(48.dp)
              .testTag("hud_interact_button")
          ) {
            Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.hud_interact_label),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold
            )
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          HudActionButton(
            icon = Icons.AutoMirrored.Filled.DirectionsRun,
            label = stringResource(R.string.hud_sprint_label),
            active = hud.isSprinting,
            onClick = onToggleSprint,
            tag = "hud_sprint_button"
          )
          HudActionButton(
            icon = Icons.Filled.KeyboardArrowDown,
            label = stringResource(R.string.hud_crouch_label),
            active = hud.isCrouching,
            onClick = onToggleCrouch,
            tag = "hud_crouch_button"
          )
          HudActionButton(
            icon = Icons.Filled.KeyboardArrowUp,
            label = stringResource(R.string.hud_jump_label),
            active = false,
            onClick = onJump,
            tag = "hud_jump_button"
          )
          HudActionButton(
            icon = if (hud.flashlightOn) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
            label = stringResource(R.string.hud_flashlight_label),
            active = hud.flashlightOn,
            onClick = onToggleFlashlight,
            tag = "hud_flashlight_button"
          )
        }
      }
    }
  }
}

@Composable
private fun HudActionButton(
  icon: ImageVector,
  label: String,
  active: Boolean,
  onClick: () -> Unit,
  tag: String
) {
  Surface(
    onClick = onClick,
    color = if (active) SignalCyan.copy(alpha = 0.28f) else BunkerSlate.copy(alpha = 0.82f),
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.5.dp, if (active) SignalCyan else BorderSteel),
    modifier = Modifier
      .size(58.dp)
      .testTag(tag)
  ) {
    Column(
      modifier = Modifier.fillMaxSize(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (active) SignalCyan else MistText,
        modifier = Modifier.size(22.dp)
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (active) SignalCyan else MutedSteel
      )
    }
  }
}

@Composable
private fun VirtualJoystick(
  opacity: Float,
  onVectorChange: (Float, Float) -> Unit,
  modifier: Modifier = Modifier
) {
  var knobOffset by remember { mutableStateOf(Offset.Zero) }
  val maxRadiusPx = 110f

  Box(
    modifier = modifier
      .size(132.dp)
      .alpha(opacity.coerceIn(0.35f, 1f))
      .pointerInput(Unit) {
        detectDragGestures(
          onDragEnd = {
            knobOffset = Offset.Zero
            onVectorChange(0f, 0f)
          },
          onDragCancel = {
            knobOffset = Offset.Zero
            onVectorChange(0f, 0f)
          }
        ) { change, dragAmount ->
          change.consume()
          val next = knobOffset + dragAmount
          val dist = hypot(next.x, next.y)
          val clamped = if (dist > maxRadiusPx) {
            Offset(next.x / dist * maxRadiusPx, next.y / dist * maxRadiusPx)
          } else next
          knobOffset = clamped
          // Note: Up on screen is negative Y -> forward (+1)
          onVectorChange(
            (clamped.x / maxRadiusPx).coerceIn(-1f, 1f),
            (-clamped.y / maxRadiusPx).coerceIn(-1f, 1f)
          )
        }
      },
    contentAlignment = Alignment.Center
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val center = Offset(size.width / 2f, size.height / 2f)
      val outerR = size.minDimension / 2f - 6f
      drawCircle(
        color = BunkerSlate.copy(alpha = 0.55f),
        radius = outerR,
        center = center
      )
      drawCircle(
        color = BorderSteel.copy(alpha = 0.85f),
        radius = outerR,
        center = center,
        style = Stroke(width = 3f)
      )
      val knobPos = center + knobOffset
      drawCircle(
        color = SignalCyan.copy(alpha = 0.82f),
        radius = 24.dp.toPx(),
        center = knobPos
      )
    }
  }
}
