package com.yourname.capsule.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.yourname.capsule.data.*
import com.yourname.capsule.overlay.CapsuleOverlay
import com.yourname.capsule.service.CapsuleAccessibilityService
import com.yourname.capsule.service.CapsuleNotificationListener
import com.yourname.capsule.service.ShizukuHelper
import com.yourname.capsule.widget.WidgetPickerActivity
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        runCatching {
            val disp = if (android.os.Build.VERSION.SDK_INT >= 30) display else @Suppress("DEPRECATION") windowManager.defaultDisplay
            val maxMode = disp?.supportedModes?.maxByOrNull { it.refreshRate }
            if (maxMode != null) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = maxMode.modeId
                    preferredRefreshRate = maxMode.refreshRate
                }
            }
        }
        setContent {
            val store = remember { SettingsStore(this@MainActivity) }
            val settings by store.settings.collectAsState(initial = CapsuleSettings())
            val isDark = when (settings.appTheme) {
                "LIGHT" -> false
                "DARK", "OLED" -> true
                else -> isSystemInDarkTheme()
            }
            LaunchedEffect(isDark, settings.appTheme) {
                val winColor = when {
                    settings.appTheme == "OLED" -> android.graphics.Color.BLACK
                    isDark -> 0xFF111115.toInt()
                    else -> 0xFFF8F7FC.toInt()
                }
                window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(winColor))
            }
            val scheme = when {
                settings.appTheme == "OLED" -> darkColorScheme(
                    background = Color.Black,
                    surface = Color(0xFF0A0A0E),
                    surfaceContainer = Color(0xFF14141A),
                    surfaceContainerHigh = Color(0xFF1C1C24),
                    surfaceContainerHighest = Color(0xFF24242E),
                    primary = Color(0xFFD0BCFF),
                    primaryContainer = Color(0xFF3A3054),
                    onPrimaryContainer = Color(0xFFEDE7FF),
                    secondaryContainer = Color(0xFF262630),
                    onSecondaryContainer = Color(0xFFE4E1EC),
                    tertiaryContainer = Color(0xFF262630),
                    onTertiaryContainer = Color(0xFFD0BCFF)
                )
                isDark -> darkColorScheme(
                    background = Color(0xFF111115),
                    surface = Color(0xFF141418),
                    surfaceContainer = Color(0xFF1D1D24),
                    surfaceContainerHigh = Color(0xFF25252E),
                    surfaceContainerHighest = Color(0xFF2E2E38),
                    primary = Color(0xFFD0BCFF),
                    primaryContainer = Color(0xFF3A3054),
                    onPrimaryContainer = Color(0xFFEDE7FF),
                    secondaryContainer = Color(0xFF282832),
                    onSecondaryContainer = Color(0xFFE4E1EC),
                    tertiaryContainer = Color(0xFF282832),
                    onTertiaryContainer = Color(0xFFD0BCFF)
                )
                else -> dynamicLightColorScheme(this)
            }
            val fontFam = when (settings.appFont) {
                "PRODUCT", "GOOGLE_SANS", "INTER", "DM_SANS" -> androidx.compose.ui.text.font.FontFamily.SansSerif
                "GEIST", "GOLOS" -> androidx.compose.ui.text.font.FontFamily.Monospace
                "NUNITO", "RUBIK" -> androidx.compose.ui.text.font.FontFamily.Serif
                else -> androidx.compose.ui.text.font.FontFamily.Default
            }
            val baseTypo = Typography()
            val appTypo = Typography(
                displayLarge = baseTypo.displayLarge.copy(fontFamily = fontFam),
                headlineMedium = baseTypo.headlineMedium.copy(fontFamily = fontFam),
                titleLarge = baseTypo.titleLarge.copy(fontFamily = fontFam),
                titleMedium = baseTypo.titleMedium.copy(fontFamily = fontFam),
                bodyLarge = baseTypo.bodyLarge.copy(fontFamily = fontFam),
                bodyMedium = baseTypo.bodyMedium.copy(fontFamily = fontFam),
                bodySmall = baseTypo.bodySmall.copy(fontFamily = fontFam),
                labelLarge = baseTypo.labelLarge.copy(fontFamily = fontFam)
            )
            MaterialTheme(colorScheme = scheme, typography = appTypo) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    MaterialCapsuleAppUi(store, settings)
                }
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun MaterialCapsuleAppUi(store: SettingsStore, settings: CapsuleSettings) {
        var tab by remember { mutableIntStateOf(0) }
        var showCalibration by remember { mutableStateOf(false) }
        var showAnimations by remember { mutableStateOf(false) }
        var autoCalibChecked by remember { mutableStateOf(false) }
        LaunchedEffect(settings.hasCompletedCalibration) {
            if (!autoCalibChecked) {
                autoCalibChecked = true
                if (!settings.hasCompletedCalibration) showCalibration = true
            }
        }
        var showAddShortcut by remember { mutableStateOf(false) }
        var showNotifApps by remember { mutableStateOf(false) }
        var showMediaApps by remember { mutableStateOf(false) }

        if (showCalibration) {
            CalibrationScreen(
                settings = settings,
                onUpdateLive = { updated -> lifecycleScope.launch { store.save(updated) } },
                onFinish = { finalSettings ->
                    lifecycleScope.launch { store.save(finalSettings) }
                    showCalibration = false
                }
            )
            return
        }

        if (showAnimations) {
            AnimationSettingsScreen(
                settings = settings,
                onSave = { updated -> lifecycleScope.launch { store.save(updated) } },
                onBack = { showAnimations = false }
            )
            return
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Material Capsule", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            Text(
                                when (tab) {
                                    0 -> "Status & Setup"
                                    1 -> "Dynamic & Action Cards"
                                    2 -> "System Capsule Events"
                                    else -> "Appearance, Shaders & Gestures"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        FilledTonalIconButton(onClick = {
                            CapsuleOverlay.activeNotifPopup.value = com.yourname.capsule.overlay.NotificationEvent(
                                pkg = packageName,
                                title = "Michael",
                                text = "Hey, please feed the cat this evening!",
                                key = "demo_${System.currentTimeMillis()}",
                                time = System.currentTimeMillis()
                            )
                        }) {
                            Icon(Icons.Rounded.Notifications, contentDescription = "Test Notif Popup")
                        }
                        FilledTonalIconButton(onClick = { CapsuleOverlay.showMiniEvent("Material Capsule Ready") }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Test")
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Rounded.Home, null) }, label = { Text("Home") })
                    NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Rounded.ViewCarousel, null) }, label = { Text("Cards") })
                    NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Icon(Icons.Rounded.Bolt, null) }, label = { Text("Events") })
                    NavigationBarItem(selected = tab == 3, onClick = { tab = 3 }, icon = { Icon(Icons.Rounded.Tune, null) }, label = { Text("Style") })
                }
            }
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                when (tab) {
                    0 -> HomeTab(settings = settings, onOpenCalibration = { showCalibration = true })
                    1 -> CardsTab(store = store, settings = settings, onAddShortcut = { showAddShortcut = true }, onNotifApps = { showNotifApps = true }, onMediaApps = { showMediaApps = true })
                    2 -> EventsTab(store, settings)
                    3 -> SettingsScreen(
                        store = store,
                        settings = settings,
                        onOpenCalibration = { showCalibration = true },
                        onOpenAnimations = { showAnimations = true }
                    ) { updated -> lifecycleScope.launch { store.save(updated) } }
                }
            }
        }

        if (showAddShortcut) AddShortcutDialog(onDismiss = { showAddShortcut = false })
        if (showNotifApps) NotifAppsDialog(onDismiss = { showNotifApps = false })
        if (showMediaApps) MediaAppsDialog(store, settings, onDismiss = { showMediaApps = false })
    }

    @Composable
    private fun HomeTab(settings: CapsuleSettings, onOpenCalibration: () -> Unit) {
        val a11yEnabled = CapsuleAccessibilityService.instance != null ||
            Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)?.contains(packageName) == true
        val notifEnabled = CapsuleNotificationListener.instance != null ||
            Settings.Secure.getString(contentResolver, "enabled_notification_listeners")?.contains(packageName) == true
        val writeSettings = Settings.System.canWrite(this)
        val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (a11yEnabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(
                            modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (a11yEnabled) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                null,
                                tint = if (a11yEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(if (a11yEnabled) "Capsule Service Active" else "Service Disabled", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(
                                if (a11yEnabled) "All Pro features unlocked • Tap Capsule to expand" else "Enable Accessibility below to show Material Capsule",
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            item {
                PermissionCard(
                    icon = Icons.Rounded.CameraAlt,
                    title = "Calibrate Camera Cutout",
                    subtitle = if (settings.hasCompletedCalibration) "Camera cutout calibrated • Tap to adjust" else "First-time setup: place the red circle under your camera hole",
                    granted = settings.hasCompletedCalibration,
                    onClick = onOpenCalibration
                )
            }
            item {
                PermissionCard(
                    icon = Icons.Rounded.AccessibilityNew,
                    title = "Accessibility Service",
                    subtitle = "Draw capsule overlay & enable lock/screenshot/scroll-to-top gestures",
                    granted = a11yEnabled,
                    onClick = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                )
            }
            item {
                PermissionCard(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Notification Access",
                    subtitle = "Media player, calls, Google Clock timers, live progress & notifications",
                    granted = notifEnabled,
                    onClick = { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                )
            }
            item {
                PermissionCard(
                    icon = Icons.Rounded.BrightnessMedium,
                    title = "Modify System Settings",
                    subtitle = "Adjust screen brightness directly from the capsule",
                    granted = writeSettings,
                    onClick = { startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName"))) }
                )
            }
            item {
                PermissionCard(
                    icon = Icons.Rounded.Security,
                    title = "Camera, Call, Contacts & Bluetooth",
                    subtitle = "Flashlight, QR scanner, contact shortcuts & headset battery",
                    granted = false,
                    onClick = {
                        permLauncher.launch(arrayOf(
                            Manifest.permission.CAMERA,
                            Manifest.permission.READ_CONTACTS,
                            Manifest.permission.CALL_PHONE,
                            Manifest.permission.READ_PHONE_STATE,
                            Manifest.permission.ANSWER_PHONE_CALLS,
                            Manifest.permission.BLUETOOTH_CONNECT
                        ))
                    }
                )
            }
            item {
                PermissionCard(
                    icon = Icons.Rounded.Terminal,
                    title = "Shizuku (Optional)",
                    subtitle = "Hide clock & status bar icons cleanly",
                    granted = ShizukuHelper.hasPermission(),
                    onClick = { ShizukuHelper.requestPermission() }
                )
            }
        }
    }

    @Composable
    private fun CardsTab(
        store: SettingsStore,
        settings: CapsuleSettings,
        onAddShortcut: () -> Unit,
        onNotifApps: () -> Unit,
        onMediaApps: () -> Unit
    ) {
        val cardEntries = remember {
            listOf(
                Triple(CardType.MEDIA, Icons.Rounded.MusicNote, "Album art, Palette colors, rotating cover & controls"),
                Triple(CardType.NOTIFICATIONS, Icons.Rounded.Notifications, "Inline reply, open & auto-remove"),
                Triple(CardType.PROGRESS, Icons.Rounded.Download, "Live updates for Maps, Play Store & downloads"),
                Triple(CardType.CALL, Icons.Rounded.Call, "Answer, decline & manage incoming calls"),
                Triple(CardType.TIMER, Icons.Rounded.Timer, "Google Clock sync (+1 min) & built-in countdown"),
                Triple(CardType.CHARGING, Icons.Rounded.BatteryChargingFull, "AC/USB/Wireless status & °C/°F temp"),
                Triple(CardType.FLASHLIGHT, Icons.Rounded.FlashlightOn, "Torch toggle + Android 13+ brightness strength"),
                Triple(CardType.SHORTCUTS, Icons.Rounded.Apps, "Apps, Contacts & Broadcast Intents"),
                Triple(CardType.SLIDER, Icons.Rounded.Tune, "Brightness & Media Volume sliders"),
                Triple(CardType.BARCODE, Icons.Rounded.QrCode2, "10 barcode formats + Camera QR scanner"),
                Triple(CardType.WIDGET, Icons.Rounded.Widgets, "Embed any Android home-screen widget"),
                Triple(CardType.SEARCH, Icons.Rounded.Search, "Instant app search inside capsule")
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = onAddShortcut, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Shortcut / Broadcast", fontSize = 12.sp)
                        }
                        FilledTonalButton(onClick = onNotifApps, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.FilterList, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Notif Apps", fontSize = 12.sp)
                        }
                    }
                    OutlinedButton(onClick = onMediaApps, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.MusicOff, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Media Apps Filter (${settings.excludedMediaApps.size} hidden)")
                    }
                }
            }
            items(cardEntries, key = { it.first.name }) { (type, icon, desc) ->
                val isEnabled = !settings.disabledCards.contains(type.name)
                ElevatedCard(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth().clickable { CapsuleOverlay.expandedCard.value = type }
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(type.name.lowercase().replaceFirstChar { it.uppercase() }, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(desc, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (type == CardType.WIDGET) {
                            TextButton(onClick = { startActivity(Intent(this@MainActivity, WidgetPickerActivity::class.java)) }) {
                                Text("Pick")
                            }
                        }
                        Switch(
                            checked = isEnabled,
                            onCheckedChange = { on ->
                                lifecycleScope.launch {
                                    val next = if (on) settings.disabledCards - type.name else settings.disabledCards + type.name
                                    store.save(settings.copy(disabledCards = next))
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun EventsTab(store: SettingsStore, settings: CapsuleSettings) {
        val events = remember {
            listOf(
                Triple("CHARGING_STARTED", "Charging started", Icons.Rounded.BatteryChargingFull),
                Triple("CHARGING_STOPPED", "Charging stopped", Icons.Rounded.PowerOff),
                Triple("LOW_BATTERY", "Low battery (5%)", Icons.Rounded.BatteryAlert),
                Triple("WIFI_CONNECTED", "Wi-Fi connected", Icons.Rounded.Wifi),
                Triple("WIFI_DISCONNECTED", "Wi-Fi disconnected", Icons.Rounded.WifiOff),
                Triple("VPN_ON", "VPN connected", Icons.Rounded.VpnKey),
                Triple("BLUETOOTH_ON", "Bluetooth on", Icons.Rounded.Bluetooth),
                Triple("BLUETOOTH_OFF", "Bluetooth off", Icons.Rounded.BluetoothDisabled),
                Triple("HEADPHONES_CONNECTED", "Headphones connected", Icons.Rounded.Headphones),
                Triple("HEADPHONES_DISCONNECTED", "Headphones disconnected", Icons.Rounded.HeadsetOff),
                Triple("AIRPLANE_ON", "Airplane mode on", Icons.Rounded.AirplanemodeActive),
                Triple("AIRPLANE_OFF", "Airplane mode off", Icons.Rounded.AirplanemodeInactive),
                Triple("SOUND_MODE", "Sound mode (Ring / Vibrate / Silent)", Icons.AutoMirrored.Rounded.VolumeUp),
                Triple("DND_MODE", "Do Not Disturb", Icons.Rounded.DoNotDisturbOn),
                Triple("BATTERY_SAVER", "Battery Saver", Icons.Rounded.BatterySaver),
                Triple("AUTO_ROTATE", "Display rotation", Icons.Rounded.ScreenRotation),
                Triple("ADAPTIVE_BRIGHTNESS", "Adaptive brightness", Icons.Rounded.BrightnessAuto),
                Triple("LOCATION_MODE", "Location", Icons.Rounded.LocationOn),
                Triple("USB_DEVICE", "USB device", Icons.Rounded.Usb),
                Triple("DARK_THEME", "Dark theme switch", Icons.Rounded.DarkMode),
                Triple("DEVICE_UNLOCK", "Device unlock", Icons.Rounded.LockOpen)
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(events, key = { it.first }) { (key, title, icon) ->
                val enabled = !settings.disabledEvents.contains(key)
                ElevatedCard(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth().clickable { CapsuleOverlay.showMiniEvent(title) }
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                        }
                        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Switch(
                            checked = enabled,
                            onCheckedChange = { on ->
                                lifecycleScope.launch {
                                    val next = if (on) settings.disabledEvents - key else settings.disabledEvents + key
                                    store.save(settings.copy(disabledEvents = next))
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun PermissionCard(icon: ImageVector, title: String, subtitle: String, granted: Boolean, onClick: () -> Unit) {
        ElevatedCard(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.size(42.dp).clip(CircleShape).background(
                        if (granted) Color(0xFF4CAF50).copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = if (granted) Color(0xFF4CAF50) else MaterialTheme.colorScheme.primary)
                }
                Column(Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(
                    if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.ChevronRight,
                    null,
                    tint = if (granted) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    @Composable
    private fun AddShortcutDialog(onDismiss: () -> Unit) {
        var kind by remember { mutableStateOf("BROADCAST") }
        var label by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("") }
        var extraKey by remember { mutableStateOf("") }
        var extraVal by remember { mutableStateOf("") }
        val pm = packageManager
        val installedApps = remember {
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
                .distinctBy { it.first }.sortedBy { it.second }
        }
        val contactPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
            if (uri != null) {
                contentResolver.query(uri, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idIdx = c.getColumnIndex(ContactsContract.Contacts._ID)
                        val nameIdx = c.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                        if (nameIdx >= 0) label = c.getString(nameIdx) ?: ""
                        if (idIdx >= 0) {
                            val cid = c.getString(idIdx)
                            contentResolver.query(
                                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                                null,
                                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                                arrayOf(cid),
                                null
                            )?.use { pc ->
                                if (pc.moveToFirst()) {
                                    val numIdx = pc.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                                    if (numIdx >= 0) target = pc.getString(numIdx) ?: ""
                                }
                            }
                        }
                    }
                }
            }
        }

        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Add Shortcut (App / Contact / Broadcast)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("APP", "CONTACT", "BROADCAST").forEach { k ->
                            FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k) })
                        }
                    }
                    OutlinedTextField(label, { label = it }, label = { Text("Label") })
                    OutlinedTextField(target, { target = it }, label = {
                        Text(when (kind) { "APP" -> "Package Name"; "CONTACT" -> "Phone Number"; else -> "Broadcast Action" })
                    })
                    if (kind == "CONTACT") {
                        OutlinedButton(onClick = { contactPicker.launch(null) }) { Text("Pick Contact from Phone") }
                    }
                    if (kind == "APP") {
                        LazyColumn(modifier = Modifier.height(140.dp)) {
                            items(installedApps) { (pkg, lbl) ->
                                Text(
                                    lbl,
                                    modifier = Modifier.fillMaxWidth().clickable { target = pkg; if (label.isBlank()) label = lbl }.padding(vertical = 6.dp),
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                    if (kind == "BROADCAST") {
                        OutlinedTextField(extraKey, { extraKey = it }, label = { Text("Extra Key (Optional)") })
                        OutlinedTextField(extraVal, { extraVal = it }, label = { Text("Extra Value (Optional)") })
                        OutlinedButton(onClick = {
                            if (target.isNotBlank()) {
                                sendBroadcast(Intent(target).apply {
                                    if (extraKey.isNotBlank()) putExtra(extraKey, extraVal)
                                })
                            }
                        }) { Text("Send Test") }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val extras = if (kind == "BROADCAST" && extraKey.isNotBlank()) "$extraKey=$extraVal" else null
                    lifecycleScope.launch {
                        CapsuleDatabase.get(this@MainActivity).cardDao().insertShortcut(
                            Shortcut(cardId = 1L, kind = kind, target = target, extrasJson = extras, label = label)
                        )
                    }
                    onDismiss()
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
        )
    }

    @Composable
    private fun MediaAppsDialog(store: SettingsStore, settings: CapsuleSettings, onDismiss: () -> Unit) {
        val pm = packageManager
        val apps = remember {
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
                .distinctBy { it.first }.sortedBy { it.second }
        }
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Media Applications (Uncheck to Hide)") },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(apps) { (pkg, lbl) ->
                        val isAllowed = !settings.excludedMediaApps.contains(pkg)
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                lifecycleScope.launch {
                                    val next = if (isAllowed) settings.excludedMediaApps + pkg else settings.excludedMediaApps - pkg
                                    store.save(settings.copy(excludedMediaApps = next))
                                }
                            }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = isAllowed, onCheckedChange = null)
                            Spacer(Modifier.width(8.dp))
                            Text(lbl)
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = onDismiss) { Text("Done") } }
        )
    }

    @Composable
    private fun NotifAppsDialog(onDismiss: () -> Unit) {
        val pm = packageManager
        val apps = remember {
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
                .distinctBy { it.first }.sortedBy { it.second }
        }
        val disabled = remember { mutableStateListOf<String>() }
        LaunchedEffect(Unit) {
            disabled.clear()
            disabled.addAll(CapsuleDatabase.get(this@MainActivity).cardDao().disabledNotifApps().map { it.packageName })
        }
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Notification Apps (Uncheck to Hide)") },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(apps, key = { it.first }) { (pkg, lbl) ->
                        val isOn = !disabled.contains(pkg)
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                lifecycleScope.launch {
                                    val next = !isOn
                                    CapsuleDatabase.get(this@MainActivity).cardDao().upsertApp(NotificationApp(pkg, next))
                                    if (next) disabled.remove(pkg) else disabled.add(pkg)
                                }
                            }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = isOn, onCheckedChange = null)
                            Spacer(Modifier.width(8.dp))
                            Text(lbl, modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                runCatching {
                                    startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
                                    })
                                }
                            }) {
                                Icon(Icons.Rounded.Settings, contentDescription = "App Notif Settings", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = onDismiss) { Text("Done") } }
        )
    }
}
