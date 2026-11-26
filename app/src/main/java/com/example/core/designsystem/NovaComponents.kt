package com.example.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.CapabilityState
import com.example.core.model.SystemStatus
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaMonoSmall

enum class AppLanguage(val code: String, val displayName: String) {
    EN("en", "English"),
    BN("bn", "বাংলা"),
}

@Immutable
data class NovaUiStrings(
    val brandTitle: String,
    val brandSubtitle: String,
    val navHome: String,
    val navGames: String,
    val navMapper: String,
    val navDevices: String,
    val navSettings: String,
    val activationCenter: String,
    val diagnostics: String,
    val keyboardTest: String,
    val mouseTest: String,
    val calibration: String,
    val accessibilityGestureTest: String,
    val quickActions: String,
    val systemStatus: String,
    val activeProfile: String,
    val recentProfiles: String,
    val noProfileSelected: String,
    val refresh: String,
    val verify: String,
    val openSettings: String,
    val save: String,
    val cancel: String,
    val delete: String,
    val duplicate: String,
    val exportJson: String,
    val importJson: String,
    val externalKeyboard: String,
    val externalMouse: String,
    val shizukuService: String,
    val accessibilityService: String,
    val overlayPermission: String,
    val rootEnvironment: String,
)

val EnglishNovaStrings = NovaUiStrings(
    brandTitle = "NOVA KEYMAPPER",
    brandSubtitle = "Tactical Input & Layout Engine",
    navHome = "Home",
    navGames = "Games",
    navMapper = "Mapper",
    navDevices = "Devices",
    navSettings = "Settings",
    activationCenter = "Activation Center",
    diagnostics = "Diagnostics",
    keyboardTest = "Keyboard Test",
    mouseTest = "Mouse Test",
    calibration = "Calibration",
    accessibilityGestureTest = "Gesture Test",
    quickActions = "Quick Actions",
    systemStatus = "Live System Status",
    activeProfile = "Active Profile",
    recentProfiles = "Saved Profiles",
    noProfileSelected = "No profile active",
    refresh = "Refresh",
    verify = "Verify",
    openSettings = "Open Settings",
    save = "Save",
    cancel = "Cancel",
    delete = "Delete",
    duplicate = "Duplicate",
    exportJson = "Export JSON",
    importJson = "Import JSON",
    externalKeyboard = "External Keyboard",
    externalMouse = "External Mouse",
    shizukuService = "Shizuku",
    accessibilityService = "Accessibility",
    overlayPermission = "Overlay",
    rootEnvironment = "Root (Optional)",
)

val BanglaNovaStrings = NovaUiStrings(
    brandTitle = "নোভা কীম্যাপার",
    brandSubtitle = "কীবোর্ড ও মাউস লেআউট ইঞ্জিন",
    navHome = "হোম",
    navGames = "গেমস",
    navMapper = "ম্যাপার",
    navDevices = "ডিভাইস",
    navSettings = "সেটিংস",
    activationCenter = "অ্যাক্টিভেশন সেন্টার",
    diagnostics = "ডায়াগনস্টিকস",
    keyboardTest = "কীবোর্ড টেস্ট",
    mouseTest = "মাউস টেস্ট",
    calibration = "ক্যালিব্রেশন",
    accessibilityGestureTest = "জেসচার টেস্ট",
    quickActions = "দ্রুত অ্যাকশন",
    systemStatus = "লাইভ সিস্টেম স্ট্যাটাস",
    activeProfile = "সক্রিয় প্রোফাইল",
    recentProfiles = "সংরক্ষিত প্রোফাইল",
    noProfileSelected = "কোনো প্রোফাইল নির্বাচন করা হয়নি",
    refresh = "রিফ্রেশ",
    verify = "যাচাই করুন",
    openSettings = "সেটিংস খুলুন",
    save = "সংরক্ষণ",
    cancel = "বাতিল",
    delete = "মুছুন",
    duplicate = "ডুপ্লিকেট",
    exportJson = "JSON এক্সপোর্ট",
    importJson = "JSON ইমপোর্ট",
    externalKeyboard = "এক্সটার্নাল কীবোর্ড",
    externalMouse = "এক্সটার্নাল মাউস",
    shizukuService = "শিজুকু (Shizuku)",
    accessibilityService = "অ্যাক্সেসিবিলিটি",
    overlayPermission = "ওভারলে",
    rootEnvironment = "রুট (ঐচ্ছিক)",
)

val LocalNovaStrings = staticCompositionLocalOf { EnglishNovaStrings }

@Composable
fun NovaCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    borderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val novaColors = LocalNovaColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (elevated) novaColors.surfaceElevated else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor ?: novaColors.border),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content,
        )
    }
}

@Composable
fun NovaSectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalNovaColors.current.textSecondary,
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun StatusPill(
    status: SystemStatus,
    modifier: Modifier = Modifier,
) {
    val novaColors = LocalNovaColors.current
    val (tint, label) = when (status) {
        SystemStatus.READY -> novaColors.success to "READY"
        SystemStatus.RUNNING -> novaColors.success to "RUNNING"
        SystemStatus.LIMITED -> novaColors.warning to "LIMITED"
        SystemStatus.PERMISSION_REQUIRED -> novaColors.warning to "PERMISSION REQUIRED"
        SystemStatus.UNAUTHORIZED -> novaColors.error to "UNAUTHORIZED"
        SystemStatus.FAILED -> novaColors.error to "FAILED"
        SystemStatus.UNAVAILABLE -> novaColors.error to "UNAVAILABLE"
        SystemStatus.NOT_INSTALLED -> novaColors.textSecondary to "NOT INSTALLED"
        SystemStatus.NOT_CONNECTED -> novaColors.textSecondary to "NOT CONNECTED"
        SystemStatus.OFFLINE -> novaColors.textSecondary to "OFFLINE"
        SystemStatus.NOT_TESTED -> novaColors.purple to "NOT TESTED"
    }
    NovaBadge(text = label, tint = tint, modifier = modifier)
}

@Composable
fun CapabilityBadge(
    state: CapabilityState,
    modifier: Modifier = Modifier,
) {
    val novaColors = LocalNovaColors.current
    val (tint, label) = when (state) {
        CapabilityState.VERIFIED -> novaColors.success to "VERIFIED"
        CapabilityState.LIMITED -> novaColors.warning to "LIMITED"
        CapabilityState.PERMISSION_REQUIRED -> novaColors.warning to "PERMISSION REQ"
        CapabilityState.UNAVAILABLE -> novaColors.error to "UNAVAILABLE"
        CapabilityState.NOT_TESTED -> novaColors.purple to "NOT TESTED"
    }
    NovaBadge(text = label, tint = tint, modifier = modifier)
}

@Composable
fun NovaBadge(
    text: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(tint),
            )
            Text(
                text = text,
                style = NovaMonoSmall.copy(fontWeight = FontWeight.Bold),
                color = tint,
            )
        }
    }
}

@Composable
fun NovaWarningBanner(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    isInfo: Boolean = false,
) {
    val novaColors = LocalNovaColors.current
    val tint = if (isInfo) novaColors.cyan else novaColors.warning
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = tint.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = if (isInfo) Icons.Outlined.Info else Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = tint,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
fun NovaEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val novaColors = LocalNovaColors.current
    NovaCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(novaColors.cyan.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = novaColors.cyan,
                    modifier = Modifier.size(26.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = novaColors.textSecondary,
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(4.dp))
                action()
            }
        }
    }
}
