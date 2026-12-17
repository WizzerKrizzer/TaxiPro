package com.taxipro.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.taxipro.data.db.AppLanguage
import com.taxipro.ui.theme.LocalSettings

@Composable
fun LocationPermissionScreen(onGranted: () -> Unit) {
    val tc   = LocalThemeColors.current
    val isBg = LocalSettings.current.language == AppLanguage.BG
    var step by remember { mutableStateOf(1) }  // 1 = fine location, 2 = background

    // Step 1: Fine + Coarse location
    val step1Launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                step = 2  // Ask background permission next
            } else {
                onGranted()
            }
        }
    }

    // Step 2: Background location (Android 10+)
    val step2Launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        // Background is optional — proceed either way
        onGranted()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tc.background)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.LocationOn, null,
            tint = tc.accent, modifier = Modifier.size(80.dp))
        Spacer(Modifier.height(24.dp))

        if (step == 1) {
            Text(if (isBg) "Нужен е GPS достъп" else "GPS Access Required", color = tc.textPrimary,
                fontSize = 24.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(12.dp))
            Text(
                if (isBg)
                    "TaxiPro има нужда от точна GPS локация, за да:\n\n" +
                        "- измерва точните изминати километри\n" +
                        "- засича престоя автоматично\n" +
                        "- показва реалния маршрут на картата\n" +
                        "- продължава да следи при изгасен екран"
                else
                    "TaxiPro needs precise GPS location to:\n\n" +
                        "- Measure exact kilometres driven\n" +
                        "- Detect waiting time automatically\n" +
                        "- Show the real route on the map\n" +
                        "- Keep tracking with screen off",
                color = tc.muted, fontSize = 14.sp,
                textAlign = TextAlign.Center, lineHeight = 22.sp
            )
            Spacer(Modifier.height(32.dp))
            Button(
                onClick = {
                    step1Launcher.launch(arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ))
                },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                colors   = ButtonDefaults.buttonColors(containerColor = tc.accent),
                shape    = RoundedCornerShape(14.dp)
            ) {
                Text(if (isBg) "РАЗРЕШИ GPS" else "ALLOW GPS", color = tc.background,
                    fontWeight = FontWeight.Black, fontSize = 15.sp)
            }
        } else {
            Text(if (isBg) "GPS при изгасен екран" else "Always-on GPS", color = tc.textPrimary,
                fontSize = 24.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(12.dp))
            Text(
                if (isBg)
                    "За да работи GPS при изгасен екран, натисни \"Разреши\" и после избери \"Разрешавай през цялото време\".\n\n" +
                        "Така TaxiPro може да следи маршрута, когато телефонът е в джоба ти."
                else
                    "For GPS to work with the screen off, tap 'Allow' and then select \"Allow all the time\" in the next screen.\n\n" +
                        "This lets TaxiPro keep tracking when your phone is in your pocket.",
                color = tc.muted, fontSize = 14.sp,
                textAlign = TextAlign.Center, lineHeight = 22.sp
            )
            Spacer(Modifier.height(32.dp))
            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        step2Launcher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    } else {
                        onGranted()
                    }
                },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                colors   = ButtonDefaults.buttonColors(containerColor = tc.accent),
                shape    = RoundedCornerShape(14.dp)
            ) {
                Text(if (isBg) "РАЗРЕШИ ФОНОВ GPS" else "ALLOW ALWAYS-ON GPS", color = tc.background,
                    fontWeight = FontWeight.Black, fontSize = 15.sp)
            }
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = { onGranted() }) {
                Text(if (isBg) "Пропусни засега" else "Skip for now", color = tc.muted, fontSize = 13.sp)
            }
        }
    }
}
