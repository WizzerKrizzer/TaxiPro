package com.taxipro.ui.screens

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import org.maplibre.android.geometry.LatLng
import com.taxipro.data.db.Zone
import com.taxipro.data.db.ZONE_PALETTE
import com.taxipro.data.db.parseZonePoints
import com.taxipro.data.db.pointInPolygon
import com.taxipro.data.db.serializeZonePoints
import com.taxipro.ui.theme.LocalSettings
import com.taxipro.ui.theme.LocalStrings
import com.taxipro.ui.viewmodel.RideViewModel

@Composable
fun ZoneCreatorScreen(
    rideVm: RideViewModel,
    existingZone: Zone? = null,
    onBack: () -> Unit,
) {
    val tc       = LocalThemeColors.current
    val st       = LocalStrings.current
    val settings = LocalSettings.current
    val isBg     = settings.language == com.taxipro.data.db.AppLanguage.BG

    val allZones by rideVm.allZones.collectAsStateWithLifecycle(initialValue = emptyList())
    val otherZones = remember(allZones, existingZone) {
        if (existingZone != null) allZones.filter { it.id != existingZone.id } else allZones
    }

    var zoneName by remember { mutableStateOf(existingZone?.name ?: "") }
    var isSubZone by remember { mutableStateOf((existingZone?.parentZoneId ?: 0L) > 0L) }
    var parentZoneId by remember { mutableStateOf(existingZone?.parentZoneId ?: 0L) }
    var showMainZoneHelp by remember { mutableStateOf(false) }
    var showSubZoneHelp by remember { mutableStateOf(false) }
    var showParentMenu by remember { mutableStateOf(false) }
    val zonePoints = remember {
        mutableStateListOf<LatLng>().also { list ->
            existingZone?.let { zone ->
                parseZonePoints(zone.pointsJson).forEach { point -> list.add(point) }
            }
        }
    }
    var selectedPointIndex by remember { mutableIntStateOf(-1) }
    var colorArgb by remember { mutableIntStateOf(existingZone?.color ?: ZONE_PALETTE[0]) }
    var colorAutoSet by remember { mutableStateOf(existingZone != null) }
    var showColorPicker by remember { mutableStateOf(false) }

    LaunchedEffect(allZones.size) {
        if (!colorAutoSet && existingZone == null) {
            colorArgb = ZONE_PALETTE[allZones.size % ZONE_PALETTE.size]
            colorAutoSet = true
        }
    }

    val polyColor = Color(colorArgb)
    // ── Blocked-point toast (auto-clears after 3 s) ──────────────────
    var blockedByZone by remember { mutableStateOf("") }
    LaunchedEffect(blockedByZone) {
        if (blockedByZone.isNotEmpty()) {
            kotlinx.coroutines.delay(3000)
            blockedByZone = ""
        }
    }

    // ── Validation ───────────────────────────────────────────────────
    val isDuplicateName = settings.blockDuplicateZoneName &&
        zoneName.isNotBlank() &&
        otherZones.any { it.name.trim().equals(zoneName.trim(), ignoreCase = true) }

    // Overlap check: inline so drag position changes are reflected immediately
    val pts = zonePoints.toList()
    val selectedParentZone = otherZones.firstOrNull { it.id == parentZoneId }
    val parentPts = selectedParentZone?.let { parseZonePoints(it.pointsJson) }.orEmpty()
    val subZoneOutsideParent = isSubZone && parentPts.size >= 3 && pts.any { pt ->
        !pointInPolygon(pt.latitude, pt.longitude, parentPts)
    }

    val canSave = zonePoints.size >= 3 && zoneName.isNotBlank() && !isDuplicateName &&
        (!isSubZone || parentZoneId > 0L)

    val overlappingNames = if (pts.size < 3) emptyList()
    else otherZones.filter { other ->
        if (isSubZone && other.id == parentZoneId) return@filter false
        val otherPts = parseZonePoints(other.pointsJson)
        if (otherPts.size < 3) return@filter false
        pts.any { pt -> pointInPolygon(pt.latitude, pt.longitude, otherPts) } ||
        otherPts.any { pt -> pointInPolygon(pt.latitude, pt.longitude, pts) }
    }.map { it.name }

    // ── Camera ───────────────────────────────────────────────────────
    val mapCenter = remember(existingZone) {
        existingZone?.let { zone ->
            val p = parseZonePoints(zone.pointsJson)
            if (p.isNotEmpty()) p.map { it.latitude }.average() to p.map { it.longitude }.average() else null
        } ?: (42.1500 to 24.7500)
    }
    // ── UI ───────────────────────────────────────────────────────────
    Box(Modifier.fillMaxSize()) {

        MapLibreRouteMap(
            modifier = Modifier.fillMaxSize(),
            polygons = otherZones.mapNotNull { zone ->
                val rPts = parseZonePoints(zone.pointsJson)
                if (rPts.size < 3) null else MapLibrePolygonShape(
                    points = rPts.map { it.latitude to it.longitude },
                    fillColor = Color(zone.color),
                    strokeColor = Color(zone.color),
                    fillOpacity = if (zone.parentZoneId > 0L) 0.23f else 0.15f,
                    strokeOpacity = if (zone.parentZoneId > 0L) 0.78f else 0.55f,
                    strokeWidth = if (zone.parentZoneId > 0L) 4f else 3f,
                )
            } + listOfNotNull(
                if (zonePoints.size < 3) null else MapLibrePolygonShape(
                    points = zonePoints.map { it.latitude to it.longitude },
                    fillColor = polyColor,
                    strokeColor = polyColor,
                    fillOpacity = 0.25f,
                    strokeWidth = 5f,
                )
            ),
            routes = if (zonePoints.size == 2) {
                listOf(zonePoints.map { it.latitude to it.longitude })
            } else {
                emptyList()
            },
            routeColors = listOf(polyColor),
            markers = zonePoints.mapIndexed { idx, point ->
                MapLibreMarkerPoint(
                    lat = point.latitude,
                    lng = point.longitude,
                    color = if (idx == selectedPointIndex) tc.accent else polyColor,
                    radius = if (idx == selectedPointIndex) 9f else 7f,
                )
            },
            fallbackCenter = zonePoints.firstOrNull()?.let { it.latitude to it.longitude } ?: mapCenter,
            fallbackZoom = 12.0,
            onMapClick = { lat, lng ->
                val latLng = LatLng(lat, lng)
                if (selectedPointIndex in zonePoints.indices) {
                    zonePoints[selectedPointIndex] = latLng
                } else if (settings.blockZoneOverlapPoints) {
                    val blocking = otherZones.firstOrNull { zone ->
                        if (isSubZone && zone.id == parentZoneId) return@firstOrNull false
                        pointInPolygon(latLng.latitude, latLng.longitude, parseZonePoints(zone.pointsJson))
                    }
                    if (blocking != null) blockedByZone = blocking.name else zonePoints.add(latLng)
                } else {
                    zonePoints.add(latLng)
                }
            },
        )
        // ── Top overlay ──────────────────────────────────────────────
        Column(
            Modifier
                .fillMaxWidth()
                .background(tc.background.copy(alpha = 0.93f))
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(pass = PointerEventPass.Final)
                                .changes.forEach { if (!it.isConsumed) it.consume() }
                        }
                    }
                }
        ) {
            // Back + title + colour swatch
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, null, tint = tc.accent)
                }
                Text(
                    if (existingZone != null) st.zones.zoneEditBtn else st.zones.createZoneBtn,
                    color = tc.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    Modifier
                        .size(32.dp)
                        .background(polyColor, RoundedCornerShape(8.dp))
                        .clickable { showColorPicker = true }
                )
                Spacer(Modifier.width(12.dp))
            }

            // Zone name
            OutlinedTextField(
                value         = zoneName,
                onValueChange = { zoneName = it },
                label         = { Text(st.zones.zoneNameHint, fontSize = 12.sp) },
                singleLine    = true,
                modifier      = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor   = tc.accent,
                    unfocusedBorderColor = tc.muted,
                    focusedLabelColor    = tc.accent,
                    unfocusedLabelColor  = tc.muted,
                    focusedTextColor     = tc.textPrimary,
                    unfocusedTextColor   = tc.textPrimary,
                    cursorColor          = tc.accent,
                ),
            )

            Spacer(Modifier.height(4.dp))

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ZoneTypeChip(
                    label = if (isBg) "Основна зона" else "Main zone",
                    selected = !isSubZone,
                    onHelp = { showMainZoneHelp = true },
                    modifier = Modifier.weight(1f),
                ) {
                    isSubZone = false
                    parentZoneId = 0L
                }
                ZoneTypeChip(
                    label = if (isBg) "Подзона" else "Subzone",
                    selected = isSubZone,
                    onHelp = { showSubZoneHelp = true },
                    modifier = Modifier.weight(1f),
                ) {
                    isSubZone = true
                }
            }

            if (isSubZone) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)) {
                    OutlinedButton(
                        onClick = { showParentMenu = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = tc.accent),
                    ) {
                        Text(
                            selectedParentZone?.name ?: if (isBg) "Избери основна зона" else "Select main zone",
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Start,
                            maxLines = 1,
                        )
                        Icon(Icons.Default.ArrowDropDown, null)
                    }
                    DropdownMenu(
                        expanded = showParentMenu,
                        onDismissRequest = { showParentMenu = false },
                        modifier = Modifier.background(tc.card),
                    ) {
                        otherZones.filter { it.parentZoneId == 0L }.forEach { zone ->
                            DropdownMenuItem(
                                text = { Text(zone.name, color = if (zone.id == parentZoneId) tc.accent else tc.textPrimary) },
                                onClick = {
                                    parentZoneId = zone.id
                                    showParentMenu = false
                                },
                            )
                        }
                    }
                }
            }

            // Instruction / corner count
            Text(
                if (zonePoints.size < 3)
                    st.zones.tapCornerInstruction.format(zonePoints.size + 1, 3)
                else
                    "OK ${zonePoints.size} ${st.zones.cornerCountLabel}",
                color    = if (zonePoints.size >= 3) tc.green else tc.accent,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
            )

            // Drag hint
            if (zonePoints.isNotEmpty()) {
                Text(
                    if (selectedPointIndex in zonePoints.indices) {
                        if (isBg) "РўРѕС‡РєР° ${selectedPointIndex + 1}: РЅР°С‚РёСЃРЅРё РЅР° РєР°СЂС‚Р°С‚Р° Р·Р° РґР° СЏ РїСЂРµРјРµСЃС‚РёС€"
                        else "Point ${selectedPointIndex + 1}: tap the map to move it"
                    } else {
                        if (isBg) "РР·Р±РµСЂРё С‚РѕС‡РєР° РѕС‚РґРѕР»Сѓ Р·Р° РїСЂРµРјРµСЃС‚РІР°РЅРµ"
                        else "Select a point below to move it"
                    },
                    color    = tc.muted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                )
            }

            // Blocked-point toast
            if (blockedByZone.isNotEmpty()) {
                val msg = "${if (isBg) "Блокирано" else "Blocked"}: ${st.prefs.blockOverlapSub.substringBefore('.')} \"$blockedByZone\""
                Text(msg, color = tc.red, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
            }

            // Polygon overlap warning
            if (overlappingNames.isNotEmpty()) {
                Text(
                    "${if (isBg) "Внимание" else "Warning"}: ${st.zones.zoneOverlapWarning}: ${overlappingNames.joinToString(", ")}",
                    color = Color(0xFFFF9A3C), fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
            }

            if (subZoneOutsideParent) {
                Text(
                    if (isBg) "Внимание: Някои точки на подзоната са извън избраната основна зона."
                    else "Warning: Some subzone points are outside the selected main zone.",
                    color = Color(0xFFFF9A3C), fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
            }

            // Duplicate name warning
            if (isDuplicateName) {
                Text(
                    "${if (isBg) "Блокирано" else "Blocked"}: ${st.prefs.blockDupNameSub}",
                    color = tc.red, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
            }

            if (zonePoints.isNotEmpty()) {
                LazyRow(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(zonePoints.size) { idx ->
                        val selected = idx == selectedPointIndex
                        AssistChip(
                            onClick = { selectedPointIndex = if (selected) -1 else idx },
                            label = { Text("${idx + 1}") },
                            leadingIcon = {
                                Box(
                                    Modifier
                                        .size(8.dp)
                                        .background(if (selected) tc.accent else polyColor, CircleShape)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = if (selected) tc.accent.copy(alpha = 0.18f) else tc.card,
                                labelColor = if (selected) tc.accent else tc.textPrimary,
                            ),
                        )
                    }
                }
            }
            // Undo + Save
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment     = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick  = {
                        if (zonePoints.isNotEmpty()) {
                            zonePoints.removeAt(zonePoints.size - 1)
                            if (selectedPointIndex >= zonePoints.size) selectedPointIndex = -1
                        }
                    },
                    enabled  = zonePoints.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    colors   = ButtonDefaults.outlinedButtonColors(contentColor = tc.muted),
                    shape    = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.Undo, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBg) "Назад" else "Undo")
                }

                Button(
                    onClick = {
                        if (!canSave) return@Button
                        val savePoints = zonePoints.toList()
                        if (existingZone != null) {
                            rideVm.updateZone(existingZone.copy(
                                name       = zoneName.trim(),
                                pointsJson = serializeZonePoints(savePoints),
                                color      = colorArgb,
                                parentZoneId = if (isSubZone) parentZoneId else 0L,
                            ))
                        } else {
                            rideVm.addZone(zoneName.trim(), savePoints, colorArgb, if (isSubZone) parentZoneId else 0L)
                        }
                        onBack()
                    },
                    enabled  = canSave,
                    modifier = Modifier.weight(2f).height(48.dp),
                    colors   = ButtonDefaults.buttonColors(containerColor = tc.accent),
                    shape    = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.Save, null, tint = tc.background,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (existingZone != null) st.zones.zoneEditBtn else st.zones.createZoneBtn,
                        color = tc.background, fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // ── Colour picker dialog ──────────────────────────────────────
        if (showColorPicker) {
            Dialog(onDismissRequest = { showColorPicker = false }) {
                val tc2 = LocalThemeColors.current
                Card(
                    shape    = RoundedCornerShape(20.dp),
                    colors   = CardDefaults.cardColors(containerColor = tc2.card),
                    modifier = Modifier.padding(8.dp),
                ) {
                    Column(
                        modifier            = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        // ── Copy from existing zone ───────────────
                        if (allZones.isNotEmpty()) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    st.zones.copyColorFromZone,
                                    color    = tc2.muted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    items(items = allZones, key = { it.id }) { zone ->
                                        val zoneColor = Color(zone.color)
                                        val isSelected = zone.color == colorArgb
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                            modifier = Modifier
                                                .clickable { colorArgb = zone.color }
                                                .padding(4.dp),
                                        ) {
                                            Box(
                                                Modifier
                                                    .size(32.dp)
                                                    .background(zoneColor, CircleShape)
                                                    .then(
                                                        if (isSelected)
                                                            Modifier.border(2.5.dp, tc2.textPrimary, CircleShape)
                                                        else
                                                            Modifier.border(1.dp, tc2.muted.copy(alpha = 0.4f), CircleShape)
                                                    )
                                            )
                                            Text(
                                                zone.name,
                                                color    = if (isSelected) tc2.textPrimary else tc2.muted,
                                                fontSize = 9.sp,
                                                textAlign = TextAlign.Center,
                                                maxLines  = 1,
                                                modifier  = Modifier.widthIn(max = 44.dp),
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = tc2.surface, thickness = 0.5.dp)
                            }
                        }

                        // ── Colour wheel ──────────────────────────
                        ColorWheelPicker(
                            initialColor    = Color(colorArgb),
                            onColorSelected = { colorArgb = it.toArgb() },
                            modifier        = Modifier.fillMaxWidth().aspectRatio(1f),
                        )

                        // ── Preview swatch ────────────────────────
                        Box(
                            Modifier.fillMaxWidth().height(36.dp)
                                .background(Color(colorArgb), RoundedCornerShape(10.dp))
                        )

                        // ── OK ────────────────────────────────────
                        Button(
                            onClick  = { showColorPicker = false },
                            modifier = Modifier.fillMaxWidth(),
                            colors   = ButtonDefaults.buttonColors(containerColor = tc2.accent),
                            shape    = RoundedCornerShape(12.dp),
                        ) {
                            Text("OK", color = tc2.background, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (showMainZoneHelp) {
            ZoneTypeHelpDialog(
                title = if (isBg) "Основна зона" else "Main zone",
                text = if (isBg)
                    "Голяма зона или район. Курсовете в нея се броят към общата статистика на тази зона, включително ако попадат и в нейна подзона."
                else
                    "A larger zone or district. Rides inside it count toward this zone's overall statistics, including rides that also fall inside one of its subzones.",
                onDismiss = { showMainZoneHelp = false },
            )
        }
        if (showSubZoneHelp) {
            ZoneTypeHelpDialog(
                title = if (isBg) "Подзона" else "Subzone",
                text = if (isBg)
                    "По-малка зона вътре в основна зона. Курсът се брои и към основната зона, и отделно към подзоната, за по-точна статистика."
                else
                    "A smaller zone inside a main zone. A ride counts toward both the main zone and the subzone, giving more detailed statistics.",
                onDismiss = { showSubZoneHelp = false },
            )
        }
    }
}

@Composable
private fun ZoneTypeChip(
    label: String,
    selected: Boolean,
    onHelp: () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val tc = LocalThemeColors.current
    Row(
        modifier
            .background(
                if (selected) tc.accent.copy(alpha = 0.16f) else tc.card.copy(alpha = 0.92f),
                RoundedCornerShape(12.dp),
            )
            .border(
                1.dp,
                if (selected) tc.accent else tc.muted.copy(alpha = 0.35f),
                RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            label,
            color = if (selected) tc.accent else tc.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        IconButton(onClick = onHelp, modifier = Modifier.size(24.dp)) {
            Icon(Icons.Default.HelpOutline, null, tint = tc.muted, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun ZoneTypeHelpDialog(
    title: String,
    text: String,
    onDismiss: () -> Unit,
) {
    val tc = LocalThemeColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tc.card,
        title = { Text(title, color = tc.textPrimary, fontWeight = FontWeight.Bold) },
        text = { Text(text, color = tc.muted, fontSize = 14.sp) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("OK", color = tc.accent, fontWeight = FontWeight.Bold)
            }
        },
    )
}
