package com.lifeos.hub.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.lifeos.hub.core.design.LifeOsColors

/** Icon used for a service in every list that shows it. */
fun serviceIcon(id: String): ImageVector = when (id) {
    "fitness" -> Icons.Rounded.FitnessCenter
    "expenses" -> Icons.Rounded.Payments
    "reminders" -> Icons.Rounded.TaskAlt
    "shopping" -> Icons.Rounded.AddShoppingCart
    "google" -> Icons.Rounded.Cloud
    "drive" -> Icons.Rounded.FolderShared
    "xtb", "revolut" -> Icons.Rounded.ShowChart
    "assistant" -> Icons.Rounded.AutoAwesome
    else -> Icons.Rounded.GridView
}

/** Accent colour for a service row, derived from the theme tokens. */
fun serviceTint(id: String, colors: LifeOsColors): Color = when (id) {
    "fitness" -> colors.fitness
    "expenses" -> colors.expenses
    "reminders" -> colors.task
    "shopping" -> colors.shopping
    "google" -> Color(0xFF60A5FA)
    "drive" -> colors.services
    "xtb", "revolut" -> colors.portfolio
    "assistant" -> colors.textTertiary
    else -> colors.services
}

/** Human-readable state line for a service row. */
fun serviceStatusLine(id: String, detected: Boolean, packageName: String?): String = when {
    id == "xtb" || id == "revolut" -> "Manual import · no trading access"
    id == "assistant" -> "Planned for a future release"
    packageName == null -> "Local-first · no account needed"
    detected -> "Detected on this device"
    else -> "App not installed · local mirror"
}
