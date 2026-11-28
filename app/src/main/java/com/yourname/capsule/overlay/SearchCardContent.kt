package com.yourname.capsule.overlay

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SearchCardContent() {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    val pm = ctx.packageManager
    val allApps = remember {
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
            .sortedBy { it.first }
    }
    val filtered = if (query.isBlank()) allApps.take(10) else allApps.filter { it.first.contains(query, true) }
    Column {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search apps…", color = Color.Gray) },
            modifier = Modifier.fillMaxWidth(),
            colors = TextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedContainerColor = Color(0x22FFFFFF),
                unfocusedContainerColor = Color(0x22FFFFFF)
            )
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.height(240.dp)) {
            items(filtered) { (label, pkg) ->
                Text(
                    label,
                    color = Color.White,
                    fontSize = 15.sp,
                    modifier = Modifier.fillMaxWidth().clickable {
                        pm.getLaunchIntentForPackage(pkg)?.let {
                            ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }.padding(vertical = 10.dp)
                )
            }
        }
    }
}
