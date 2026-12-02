package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.CheckInMethod
import com.example.domain.model.MembershipStatus
import com.example.ui.components.QrScannerDialog
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.DeepGreenContainer
import com.example.ui.theme.ElectricGreen
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.GymDashboardData
import com.example.util.KolkataTime

@Composable
fun CheckInScreen(
    data: GymDashboardData,
    isBusy: Boolean,
    onCheckInByQuery: (String, CheckInMethod) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }

    val today = KolkataTime.todayIso()
    val todayAttendance = remember(data.attendance, today) {
        data.attendance.filter { it.checkInDate == today }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Attendance Check-In", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                Text(
                    text = "${todayAttendance.size} members checked in today (${KolkataTime.formatDisplayDate(today)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = ElectricGreen
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                border = BorderStroke(1.dp, ElectricPurple.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { showScanner = true },
                        enabled = data.permissions.canMarkAttendance && !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("open_qr_scanner_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricGreen, contentColor = ObsidianBlack)
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text("Scan Member QR Pass", style = MaterialTheme.typography.titleMedium)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = { Text("Member ID (GM-1001) or Phone") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("checkin_id_input")
                        )
                        Button(
                            onClick = {
                                onCheckInByQuery(query, CheckInMethod.MEMBER_ID)
                                query = ""
                            },
                            enabled = data.permissions.canMarkAttendance && !isBusy && query.isNotBlank(),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("manual_checkin_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple)
                        ) {
                            Icon(Icons.Filled.HowToReg, contentDescription = "Check In")
                        }
                    }
                }
            }
        }

        // Today's Live Feed
        item {
            Text("Today's Check-Ins (${todayAttendance.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        if (todayAttendance.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, CharcoalBorder)
                ) {
                    Text(
                        text = "No check-ins recorded today yet. Scan a QR pass or enter Member ID above.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(todayAttendance, key = { it.id }) { rec ->
                val isActive = rec.membershipStatusAtCheckIn == MembershipStatus.ACTIVE.name
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, CharcoalBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = if (isActive) ElectricGreen else AmberWarning,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(rec.memberName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    text = "${rec.memberCode} • IST ${rec.checkInTime} • ${rec.method}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = TextSecondary
                                )
                            }
                        }
                        StatusBadge(
                            text = rec.membershipStatusAtCheckIn,
                            containerColor = when {
                                isActive -> DeepGreenContainer
                                rec.membershipStatusAtCheckIn == MembershipStatus.EXPIRED.name -> CrimsonContainer
                                else -> AmberContainer
                            },
                            contentColor = when {
                                isActive -> ElectricGreen
                                rec.membershipStatusAtCheckIn == MembershipStatus.EXPIRED.name -> CrimsonError
                                else -> AmberWarning
                            }
                        )
                    }
                }
            }
        }

        if (data.attendance.size > todayAttendance.size) {
            item {
                Text("Previous Check-In Logs", style = MaterialTheme.typography.titleMedium, color = NeonViolet)
            }
            items(data.attendance.filter { it.checkInDate != today }.take(20), key = { it.id }) { rec ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${rec.memberName} (${rec.memberCode})", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text("${rec.checkInDate} ${rec.checkInTime}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }
    }

    if (showScanner) {
        QrScannerDialog(
            onCodeScanned = { code ->
                showScanner = false
                onCheckInByQuery(code, CheckInMethod.QR_SCAN)
            },
            onDismiss = { showScanner = false }
        )
    }
}
