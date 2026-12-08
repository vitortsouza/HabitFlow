package com.opencode.habitflow.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.opencode.habitflow.R

enum class AppIconStyle(
    val id: String,
    val label: String,
    val emoji: String,
    val alias: String,
    @DrawableRes val previewRes: Int,
    val backgroundColor: Int,
) {
    LEAF(
        id = "leaf",
        label = "Folha",
        emoji = "🌿",
        alias = "com.opencode.habitflow.IconLeaf",
        previewRes = R.mipmap.ic_launcher_leaf,
        backgroundColor = 0xFF2E7D5B.toInt(),
    ),
    CHECK(
        id = "check",
        label = "Check",
        emoji = "✅",
        alias = "com.opencode.habitflow.IconCheck",
        previewRes = R.mipmap.ic_launcher_check,
        backgroundColor = 0xFF2F6FED.toInt(),
    ),
    SHIELD(
        id = "shield",
        label = "Escudo",
        emoji = "🛡️",
        alias = "com.opencode.habitflow.IconShield",
        previewRes = R.mipmap.ic_launcher_shield,
        backgroundColor = 0xFF6D4BC3.toInt(),
    ),
    FLAME(
        id = "flame",
        label = "Chama",
        emoji = "🔥",
        alias = "com.opencode.habitflow.IconFlame",
        previewRes = R.mipmap.ic_launcher_flame,
        backgroundColor = 0xFFC2410C.toInt(),
    ),
    STAR(
        id = "star",
        label = "Estrela",
        emoji = "⭐",
        alias = "com.opencode.habitflow.IconStar",
        previewRes = R.mipmap.ic_launcher_star,
        backgroundColor = 0xFFB7791F.toInt(),
    );

    companion object {
        fun fromId(id: String?): AppIconStyle =
            entries.firstOrNull { it.id == id } ?: LEAF
    }
}

object AppIconChanger {

    fun ensure(context: Context, style: AppIconStyle) {
        val pm = context.packageManager
        AppIconStyle.entries.forEach { option ->
            val component = ComponentName(context.packageName, option.alias)
            val current = runCatching { pm.getComponentEnabledSetting(component) }
                .getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            val target = if (option == style) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            if (current != target) {
                runCatching {
                    pm.setComponentEnabledSetting(component, target, PackageManager.DONT_KILL_APP)
                }
            }
        }
    }
}
