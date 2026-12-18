package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.ClueDocument
import com.example.model.InventoryItem
import com.example.model.InventoryItemType
import com.example.ui.theme.AbyssalBlack
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.BunkerSlate
import com.example.ui.theme.BunkerSurfaceHigh
import com.example.ui.theme.MistText
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.SignalCyan

@Composable
fun InventoryScreen(
  batteryPercent: Float,
  items: List<InventoryItem>,
  clues: List<ClueDocument>,
  onUseBattery: () -> Unit,
  onClose: () -> Unit
) {
  BackHandler(onBack = onClose)

  var selectedTab by remember { mutableIntStateOf(0) }
  var selectedClue by remember(clues) { mutableStateOf(clues.firstOrNull()) }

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
      modifier = Modifier.fillMaxSize()
    ) {
      Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column {
            Text("FIELD PACK & ARCHIVES", style = MaterialTheme.typography.headlineMedium, color = MistText)
            Text(
              "FLASHLIGHT CHARGE: ${batteryPercent.toInt()}%  •  CLUES RECOVERED: ${clues.size}/4",
              style = MaterialTheme.typography.labelSmall,
              color = SignalCyan
            )
          }
          IconButton(onClick = onClose, modifier = Modifier.testTag("inventory_close_button")) {
            Icon(Icons.Filled.Close, contentDescription = "Close Inventory", tint = MistText)
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        TabRow(
          selectedTabIndex = selectedTab,
          containerColor = BunkerSurfaceHigh,
          contentColor = SignalCyan
        ) {
          Tab(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            text = { Text("ITEMS & KEYS (${items.size})", style = MaterialTheme.typography.labelLarge) },
            modifier = Modifier.testTag("tab_items")
          )
          Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            text = { Text("CLUES & LOGS (${clues.size})", style = MaterialTheme.typography.labelLarge) },
            modifier = Modifier.testTag("tab_clues")
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (selectedTab == 0) {
          if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              Text(
                "Pack is empty. Search the Forest Outpost and Facility rooms for keycards and batteries.",
                style = MaterialTheme.typography.bodyLarge,
                color = MutedSteel
              )
            }
          } else {
            LazyColumn(
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxSize()
            ) {
              items(items, key = { it.id }) { item ->
                Surface(
                  color = BunkerSurfaceHigh,
                  shape = RoundedCornerShape(12.dp),
                  border = BorderStroke(1.dp, BorderSteel)
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                      modifier = Modifier.weight(1f)
                    ) {
                      Icon(
                        imageVector = when (item.type) {
                          InventoryItemType.KEYCARD -> Icons.Filled.Key
                          InventoryItemType.BATTERY -> Icons.Filled.BatteryChargingFull
                          InventoryItemType.MISSION_OBJECT -> Icons.Filled.Memory
                        },
                        contentDescription = null,
                        tint = when (item.type) {
                          InventoryItemType.KEYCARD -> PhosphorAmber
                          InventoryItemType.BATTERY -> SignalCyan
                          InventoryItemType.MISSION_OBJECT -> SignalCyan
                        },
                        modifier = Modifier.size(26.dp)
                      )
                      Column {
                        Text(
                          text = if (item.quantity > 1) "${item.name} x${item.quantity}" else item.name,
                          style = MaterialTheme.typography.titleMedium,
                          color = MistText
                        )
                        Text(item.description, style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
                      }
                    }

                    if (item.type == InventoryItemType.BATTERY) {
                      Spacer(modifier = Modifier.width(12.dp))
                      Button(
                        onClick = onUseBattery,
                        colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = AbyssalBlack),
                        modifier = Modifier.height(48.dp).testTag("use_battery_button")
                      ) {
                        Text("RECHARGE", style = MaterialTheme.typography.labelLarge)
                      }
                    }
                  }
                }
              }
            }
          }
        } else {
          if (clues.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              Text(
                "No logs recovered yet. Look for glowing clipboards on desks and crates.",
                style = MaterialTheme.typography.bodyLarge,
                color = MutedSteel
              )
            }
          } else {
            Row(
              modifier = Modifier.fillMaxSize(),
              horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
              LazyColumn(
                modifier = Modifier.weight(0.42f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                items(clues, key = { it.id }) { clue ->
                  val active = selectedClue?.id == clue.id
                  Surface(
                    color = if (active) SignalCyan.copy(alpha = 0.16f) else BunkerSurfaceHigh,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (active) SignalCyan else BorderSteel),
                    modifier = Modifier
                      .fillMaxWidth()
                      .clickable { selectedClue = clue }
                  ) {
                    Row(
                      modifier = Modifier.padding(12.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                      Icon(Icons.Filled.Description, contentDescription = null, tint = PhosphorAmber, modifier = Modifier.size(20.dp))
                      Column {
                        Text(clue.title, style = MaterialTheme.typography.titleMedium, color = MistText)
                        Text(clue.timestamp, style = MaterialTheme.typography.labelSmall, color = MutedSteel)
                      }
                    }
                  }
                }
              }

              Surface(
                color = BunkerSurfaceHigh,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderSteel),
                modifier = Modifier.weight(0.58f).fillMaxHeight()
              ) {
                val doc = selectedClue
                if (doc != null) {
                  Column(
                    modifier = Modifier
                      .fillMaxSize()
                      .padding(16.dp)
                      .verticalScroll(rememberScrollState())
                  ) {
                    Text(doc.timestamp, style = MaterialTheme.typography.labelSmall, color = PhosphorAmber)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(doc.title, style = MaterialTheme.typography.headlineMedium, color = MistText)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(doc.body, style = MaterialTheme.typography.bodyLarge, color = MistText.copy(alpha = 0.9f))
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
