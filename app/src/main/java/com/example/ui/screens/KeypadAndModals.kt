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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.SignalAiUiState
import com.example.model.ClueDocument
import com.example.model.EndingType
import com.example.ui.theme.AbyssalBlack
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.BunkerSlate
import com.example.ui.theme.BunkerSurfaceHigh
import com.example.ui.theme.EmergencyCrimson
import com.example.ui.theme.MistText
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.SignalCyan

@Composable
fun KeypadModal(
  onSubmitCode: (String) -> Boolean,
  onClose: () -> Unit
) {
  BackHandler(onBack = onClose)
  var entered by remember { mutableStateOf("") }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(AbyssalBlack.copy(alpha = 0.85f))
      .windowInsetsPadding(WindowInsets.safeDrawing),
    contentAlignment = Alignment.Center
  ) {
    Surface(
      color = BunkerSlate,
      shape = RoundedCornerShape(16.dp),
      border = BorderStroke(1.dp, BorderSteel),
      modifier = Modifier.widthIn(min = 290.dp, max = 350.dp)
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("STORAGE KEYPAD", style = MaterialTheme.typography.titleMedium, color = SignalCyan)
          IconButton(onClick = onClose) {
            Icon(Icons.Filled.Close, contentDescription = "Close Keypad", tint = MistText)
          }
        }

        Surface(
          color = AbyssalBlack,
          shape = RoundedCornerShape(8.dp),
          border = BorderStroke(1.dp, if (errorMsg != null) EmergencyCrimson else SignalCyan.copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        ) {
          Text(
            text = if (errorMsg != null) errorMsg!! else entered.padEnd(4, '_').chunked(1).joinToString(" "),
            style = MaterialTheme.typography.headlineMedium,
            color = if (errorMsg != null) EmergencyCrimson else SignalCyan,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 16.dp)
          )
        }

        val rows = listOf(
          listOf("1", "2", "3"),
          listOf("4", "5", "6"),
          listOf("7", "8", "9"),
          listOf("CLR", "0", "OK")
        )

        rows.forEach { row ->
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            row.forEach { key ->
              Button(
                onClick = {
                  errorMsg = null
                  when (key) {
                    "CLR" -> entered = ""
                    "OK" -> {
                      if (!onSubmitCode(entered)) {
                        errorMsg = "DENIED"
                        entered = ""
                      }
                    }
                    else -> if (entered.length < 4) entered += key
                  }
                },
                colors = ButtonDefaults.buttonColors(
                  containerColor = when (key) {
                    "OK" -> SignalCyan
                    "CLR" -> BunkerSurfaceHigh
                    else -> BunkerSurfaceHigh
                  },
                  contentColor = if (key == "OK") AbyssalBlack else MistText
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("keypad_btn_$key")
              ) {
                Text(key, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun DocumentReaderModal(
  doc: ClueDocument,
  onClose: () -> Unit
) {
  BackHandler(onBack = onClose)
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(AbyssalBlack.copy(alpha = 0.86f))
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .padding(24.dp),
    contentAlignment = Alignment.Center
  ) {
    Surface(
      color = BunkerSlate,
      shape = RoundedCornerShape(16.dp),
      border = BorderStroke(1.dp, PhosphorAmber.copy(alpha = 0.7f)),
      modifier = Modifier.widthIn(max = 560.dp)
    ) {
      Column(
        modifier = Modifier
          .padding(20.dp)
          .verticalScroll(rememberScrollState())
      ) {
        Text(doc.timestamp, style = MaterialTheme.typography.labelSmall, color = PhosphorAmber)
        Spacer(modifier = Modifier.height(4.dp))
        Text(doc.title, style = MaterialTheme.typography.headlineMedium, color = MistText)
        Spacer(modifier = Modifier.height(12.dp))
        Text(doc.body, style = MaterialTheme.typography.bodyLarge, color = MistText.copy(alpha = 0.92f))
        Spacer(modifier = Modifier.height(18.dp))
        Button(
          onClick = onClose,
          colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = AbyssalBlack),
          modifier = Modifier.align(Alignment.End).height(48.dp).testTag("close_document_button")
        ) {
          Text("STORE IN PACK", style = MaterialTheme.typography.labelLarge)
        }
      }
    }
  }
}

@Composable
fun SignalCoreChoiceModal(
  onChooseEnding: (EndingType) -> Unit
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(AbyssalBlack.copy(alpha = 0.9f))
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .padding(24.dp),
    contentAlignment = Alignment.Center
  ) {
    Surface(
      color = BunkerSlate,
      shape = RoundedCornerShape(16.dp),
      border = BorderStroke(1.5.dp, SignalCyan),
      modifier = Modifier.widthIn(max = 600.dp)
    ) {
      Column(
        modifier = Modifier.padding(22.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Text("SIGNAL CORE TRANSMITTER — 144.8 MHz", style = MaterialTheme.typography.labelSmall, color = SignalCyan)
        Text("FINAL PROTOCOL SELECTION", style = MaterialTheme.typography.headlineMedium, color = MistText)
        Text(
          "The subterranean transmitter is amplifying the entity's resonance. Choose how to end the broadcast:",
          style = MaterialTheme.typography.bodyLarge,
          color = MutedSteel
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Button(
            onClick = { onChooseEnding(EndingType.SILENCE_SIGNAL) },
            colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = AbyssalBlack),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f).height(54.dp).testTag("ending_silence_button")
          ) {
            Text("SILENCE THE SIGNAL", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          }
          OutlinedButton(
            onClick = { onChooseEnding(EndingType.BROADCAST_TRUTH) },
            border = BorderStroke(1.dp, PhosphorAmber),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f).height(54.dp).testTag("ending_broadcast_button")
          ) {
            Text("BROADCAST THE TRUTH", style = MaterialTheme.typography.labelLarge, color = PhosphorAmber)
          }
        }
      }
    }
  }
}

@Composable
fun ControlsGuideModal(onClose: () -> Unit) {
  BackHandler(onBack = onClose)
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(AbyssalBlack.copy(alpha = 0.88f))
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .padding(24.dp),
    contentAlignment = Alignment.Center
  ) {
    Surface(
      color = BunkerSlate,
      shape = RoundedCornerShape(16.dp),
      border = BorderStroke(1.dp, BorderSteel),
      modifier = Modifier.widthIn(max = 580.dp)
    ) {
      Column(
        modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("SURVIVAL & CONTROLS GUIDE", style = MaterialTheme.typography.headlineMedium, color = SignalCyan)
          IconButton(onClick = onClose) {
            Icon(Icons.Filled.Close, contentDescription = "Close Guide", tint = MistText)
          }
        }
        Text(
          "• TOUCHSCREEN: Left thumb virtual joystick moves you; drag right side of screen to look around.\n" +
            "• STEALTH & CROUCH: Tap STEALTH to crouch through low maintenance vents and reduce enemy detection.\n" +
            "• FLASHLIGHT: Toggle LIGHT to save battery. Low battery causes flickering; recharge using Packs in your Inventory.\n" +
            "• ENEMY AI: Sprinting footsteps and bright beams attract the Resonant Entity. Hide behind pillars and kill your light.\n" +
            "• KEYBOARD SUPPORT: WASD move, Shift sprint, C crouch, Space jump, F light, E interact, I pack, Esc pause.",
          style = MaterialTheme.typography.bodyLarge,
          color = MistText.copy(alpha = 0.92f)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Button(
          onClick = onClose,
          colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = AbyssalBlack),
          modifier = Modifier.align(Alignment.End).height(48.dp)
        ) {
          Text("UNDERSTOOD", style = MaterialTheme.typography.labelLarge)
        }
      }
    }
  }
}

@Composable
fun RadioDecoderModal(
  aiState: SignalAiUiState,
  zoneName: String,
  onAskDecoder: (String) -> Unit,
  onClose: () -> Unit
) {
  BackHandler(onBack = onClose)
  var query by remember { mutableStateOf("") }

  val quickPrompts = listOf(
    "Analyze my current threat & next objective",
    "Decode the 144.8 MHz signal anomaly",
    "How do I get past locked doors safely?"
  )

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
      border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.7f)),
      modifier = Modifier.widthIn(max = 640.dp)
    ) {
      Column(
        modifier = Modifier
          .padding(18.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(Icons.Filled.Radio, contentDescription = null, tint = SignalCyan, modifier = Modifier.size(22.dp))
            Column {
              Text("144.8 MHz TACTICAL DECODER", style = MaterialTheme.typography.titleMedium, color = SignalCyan)
              Text("SECTOR TELEMETRY // $zoneName", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
            }
          }
          IconButton(onClick = onClose, modifier = Modifier.testTag("radio_decoder_close_button")) {
            Icon(Icons.Filled.Close, contentDescription = "Close Radio Decoder", tint = MistText)
          }
        }

        // Quick tactical prompt chips
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          quickPrompts.forEachIndexed { idx, prompt ->
            AssistChip(
              onClick = { onAskDecoder(prompt) },
              label = {
                Text(
                  text = when (idx) {
                    0 -> "NEXT STEP"
                    1 -> "DECODE SIGNAL"
                    else -> "STEALTH & DOORS"
                  },
                  style = MaterialTheme.typography.labelSmall
                )
              },
              colors = AssistChipDefaults.assistChipColors(
                containerColor = BunkerSurfaceHigh,
                labelColor = SignalCyan
              ),
              border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = BorderSteel),
              modifier = Modifier.height(48.dp).testTag("radio_quick_prompt_$idx")
            )
          }
        }

        // Output console
        Surface(
          color = AbyssalBlack.copy(alpha = 0.85f),
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(
            1.dp,
            if (aiState is SignalAiUiState.Error) EmergencyCrimson else BorderSteel
          ),
          modifier = Modifier.fillMaxWidth()
        ) {
          Box(modifier = Modifier.padding(14.dp)) {
            when (aiState) {
              SignalAiUiState.Idle -> Text(
                "Radio carrier locked on 144.8 MHz. Select a tactical scan or transmit a question below.",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSteel
              )
              SignalAiUiState.Loading -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                CircularProgressIndicator(color = SignalCyan, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("Decoding 144.8 MHz carrier...", style = MaterialTheme.typography.bodyMedium, color = SignalCyan)
              }
              is SignalAiUiState.Streaming -> Text(
                aiState.text,
                style = MaterialTheme.typography.bodyLarge,
                color = MistText
              )
              is SignalAiUiState.Success -> Text(
                aiState.text,
                style = MaterialTheme.typography.bodyLarge,
                color = MistText
              )
              is SignalAiUiState.Error -> Text(
                "SIGNAL ERROR: ${aiState.message}",
                style = MaterialTheme.typography.bodyMedium,
                color = EmergencyCrimson
              )
            }
          }
        }

        // Custom question input row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Ask tactical radio...", color = MutedSteel) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = SignalCyan,
              unfocusedBorderColor = BorderSteel,
              focusedTextColor = MistText,
              unfocusedTextColor = MistText
            ),
            modifier = Modifier.weight(1f).testTag("radio_query_input")
          )
          Button(
            onClick = {
              if (query.isNotBlank()) {
                onAskDecoder(query)
                query = ""
              }
            },
            enabled = aiState !is SignalAiUiState.Loading && query.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = AbyssalBlack),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.height(54.dp).testTag("radio_send_button")
          ) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Transmit Query", modifier = Modifier.size(18.dp))
          }
        }
      }
    }
  }
}

