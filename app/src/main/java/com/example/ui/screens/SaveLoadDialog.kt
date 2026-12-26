package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.SaveSlotEntity
import com.example.game.model.HistoricalEra
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.BronzeSurface
import com.example.ui.theme.CrimsonBanner
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.PersianGold
import com.example.ui.theme.SandstoneMuted
import com.example.ui.theme.TurquoiseLight

@Composable
fun SaveLoadDialog(
    slots: List<SaveSlotEntity>,
    allowSaving: Boolean,
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (SaveSlotEntity) -> Unit,
    onDeleteSlot: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val slotMap = slots.associateBy { it.slotId }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(ObsidianPanel)
                .border(1.5.dp, PersianGold.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
                .padding(16.dp)
        ) {
            Text(
                text = "ذخیره و بارگذاری (آفلاین)",
                style = MaterialTheme.typography.headlineMedium,
                color = PersianGold,
                fontSize = 20.sp
            )
            Text(
                text = "تمام اطلاعات شهر، ارتش، منابع و نقشه در حافظه گوشی ذخیره می‌شوند.",
                style = MaterialTheme.typography.bodyMedium,
                color = SandstoneMuted
            )
            Spacer(Modifier.height(12.dp))

            (0..3).forEach { slotId ->
                val saved = slotMap[slotId]
                val label = if (slotId == 0) "ذخیره خودکار" else "جایگاه ذخیره $slotId"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(BronzeSurface)
                        .border(1.dp, BronzeBorder, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(label, fontWeight = FontWeight.Bold, color = PersianGold, fontSize = 13.sp)
                        if (saved != null) {
                            val era = HistoricalEra.fromId(saved.eraId)
                            Text(
                                text = "${era.titleFa} • روز ${saved.dayNumber} • جمعیت ${saved.population} • کشف ${saved.exploredPercent}٪",
                                fontSize = 11.sp,
                                color = ParchmentText
                            )
                        } else {
                            Text("خالی", fontSize = 11.sp, color = SandstoneMuted)
                        }
                    }

                    if (allowSaving && slotId > 0) {
                        IconButton(
                            onClick = { onSaveSlot(slotId) },
                            modifier = Modifier.testTag("save_slot_$slotId")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = "ذخیره", tint = PersianGold, modifier = Modifier.size(20.dp))
                        }
                    }
                    if (saved != null) {
                        IconButton(
                            onClick = { onLoadSlot(saved) },
                            modifier = Modifier.testTag("load_slot_$slotId")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = "بارگذاری", tint = TurquoiseLight, modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = { onDeleteSlot(slotId) },
                            modifier = Modifier.testTag("delete_slot_$slotId")
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "حذف", tint = CrimsonBanner, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (allowSaving) {
                    Button(
                        onClick = { onSaveSlot(1) },
                        colors = ButtonDefaults.buttonColors(containerColor = PersianGold, contentColor = ObsidianPanel),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("ذخیره سریع", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(8.dp))
                }
                OutlinedButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                    Text("بستن", color = ParchmentText)
                }
            }
        }
    }
}
