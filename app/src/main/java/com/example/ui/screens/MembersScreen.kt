package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.CheckInMethod
import com.example.domain.model.GymMember
import com.example.domain.model.MembershipStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MembershipStatusBadge
import com.example.ui.components.QrPassDialog
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.DeepPurpleContainer
import com.example.ui.theme.ElectricGreen
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.GymDashboardData
import com.example.ui.viewmodel.MemberFilter
import com.example.util.KolkataTime
import com.example.util.PdfExporter

@Composable
fun MembersScreen(
    data: GymDashboardData,
    searchQuery: String,
    selectedFilter: MemberFilter,
    onSearchChange: (String) -> Unit,
    onFilterChange: (MemberFilter) -> Unit,
    onRegisterNew: () -> Unit,
    onMemberClick: (GymMember) -> Unit,
    onQuickCheckIn: (GymMember) -> Unit
) {
    val context = LocalContext.current
    var qrMember by remember { mutableStateOf<GymMember?>(null) }

    val filtered = remember(data.members, searchQuery, selectedFilter) {
        data.members.filter { member ->
            val q = searchQuery.trim().lowercase()
            val matchesSearch = q.isBlank() ||
                member.fullName.lowercase().contains(q) ||
                member.phone.contains(q) ||
                member.memberCode.lowercase().contains(q)

            val matchesFilter = when (selectedFilter) {
                MemberFilter.ALL -> true
                MemberFilter.ACTIVE ->
                    member.membershipStatus == MembershipStatus.ACTIVE.name && !KolkataTime.isExpired(member.expiryDate)
                MemberFilter.EXPIRING_7D ->
                    member.membershipStatus != MembershipStatus.EXPIRED.name && KolkataTime.isExpiringWithin7Days(member.expiryDate)
                MemberFilter.EXPIRED ->
                    member.membershipStatus == MembershipStatus.EXPIRED.name ||
                        (member.membershipStatus == MembershipStatus.ACTIVE.name && KolkataTime.isExpired(member.expiryDate))
                MemberFilter.PENDING ->
                    member.membershipStatus == MembershipStatus.PENDING.name || member.pendingBalanceInr > 0.0
            }
            matchesSearch && matchesFilter
        }
    }

    Scaffold(
        containerColor = ObsidianBlack,
        floatingActionButton = {
            if (data.permissions.canRegisterMembers) {
                FloatingActionButton(
                    onClick = onRegisterNew,
                    containerColor = ElectricGreen,
                    contentColor = ObsidianBlack,
                    modifier = Modifier.testTag("fab_register_member")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Register Member")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Members Directory", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    Text("${filtered.size} of ${data.members.size} members", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                OutlinedButton(
                    onClick = {
                        val csv = PdfExporter.buildMembersCsv(filtered)
                        val file = PdfExporter.writeCsvFile(context, "GymMembers_${KolkataTime.todayIso()}.csv", csv)
                        PdfExporter.shareFile(context, file, "text/csv", "Export Members CSV / Excel")
                    },
                    modifier = Modifier.testTag("export_members_csv_btn")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = "Export CSV", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("CSV / Excel")
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search by name, phone, or Member ID (GM-...)") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = NeonViolet) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricPurple,
                    unfocusedBorderColor = CharcoalBorder,
                    focusedContainerColor = CharcoalSurface,
                    unfocusedContainerColor = CharcoalSurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("member_search_input")
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MemberFilter.entries) { filter ->
                    FilterChip(
                        selected = filter == selectedFilter,
                        onClick = { onFilterChange(filter) },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepPurpleContainer,
                            selectedLabelColor = NeonViolet
                        )
                    )
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateCard(
                    title = if (data.members.isEmpty()) stringResource(R.string.empty_members_title) else "No Matching Members",
                    description = if (data.members.isEmpty()) stringResource(R.string.empty_members_desc) else "Try clearing your search or status filter.",
                    actionLabel = if (data.members.isEmpty() && data.permissions.canRegisterMembers) "Register Member" else null,
                    onAction = if (data.members.isEmpty() && data.permissions.canRegisterMembers) onRegisterNew else null
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filtered, key = { it.id }) { member ->
                        MemberListCard(
                            member = member,
                            canCheckIn = data.permissions.canMarkAttendance,
                            onClick = { onMemberClick(member) },
                            onShowQr = { qrMember = member },
                            onCheckIn = { onQuickCheckIn(member) }
                        )
                    }
                }
            }
        }
    }

    qrMember?.let { m ->
        QrPassDialog(
            member = m,
            gymName = data.activeGym.gymName,
            onDismiss = { qrMember = null }
        )
    }
}

@Composable
private fun MemberListCard(
    member: GymMember,
    canCheckIn: Boolean,
    onClick: () -> Unit,
    onShowQr: () -> Unit,
    onCheckIn: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("member_card_${member.memberCode}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = BorderStroke(1.dp, CharcoalBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MemberAvatar(name = member.fullName, photoUri = member.photoUri, size = 50.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = member.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = member.memberCode,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = NeonViolet
                        )
                    }
                    Text(
                        text = "+91 ${member.phone} • ${member.planName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "Expires: ${KolkataTime.formatDisplayDate(member.expiryDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                MembershipStatusBadge(member.membershipStatus, member.expiryDate)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (member.pendingBalanceInr > 0.0) {
                    StatusBadge(
                        text = "DUE ${KolkataTime.formatInr(member.pendingBalanceInr)}",
                        containerColor = AmberContainer,
                        contentColor = AmberWarning
                    )
                } else {
                    Text(
                        text = "Paid • ${KolkataTime.formatInr(member.planPriceInr)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricGreen
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onShowQr) {
                        Icon(Icons.Filled.QrCode2, contentDescription = "Show QR Pass", tint = NeonViolet)
                    }
                    if (canCheckIn) {
                        IconButton(onClick = onCheckIn) {
                            Icon(Icons.Filled.HowToReg, contentDescription = "Quick Check-In", tint = ElectricGreen)
                        }
                    }
                }
            }
        }
    }
}
