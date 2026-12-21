package com.dimsotis.forgedesk.data

import androidx.compose.ui.graphics.Color

enum class IconMask(val radiusFraction: Float, val labelRu: String, val labelEn: String) {
    SQUIRCLE(0.26f, "Squircle", "Squircle"),
    CIRCLE(0.50f, "Круг", "Circle"),
    SQUARE(0.10f, "Квадрат", "Square"),
    NONE(0.00f, "Без маски", "No mask"),
}

enum class DockMode(val labelRu: String, val labelEn: String) {
    AUTO("Авто (1–2 строки)", "Auto (1–2 rows)"),
    SINGLE_ROW("1 строка", "1 row"),
    TWO_ROWS("2 строки", "2 rows"),
}

enum class AccordeeMode(val labelRu: String, val labelEn: String) {
    LIGHT("Светлая", "Light"),
    DARK("Тёмная", "Dark"),
    SYSTEM("Система", "System"),
}

enum class AccordeeAccent(val light: Color, val dark: Color, val labelRu: String, val labelEn: String) {
    MOSS(Color(0xFF1E8E5A), Color(0xFF34D399), "Мох", "Moss"),
    COBALT(Color(0xFF2563EB), Color(0xFF60A5FA), "Кобальт", "Cobalt"),
    CORAL(Color(0xFFD94862), Color(0xFFFB7185), "Коралл", "Coral"),
    AMBER(Color(0xFFC26A00), Color(0xFFFBBF24), "Янтарь", "Amber"),
    PLUM(Color(0xFF7C3AED), Color(0xFFA78BFA), "Слива", "Plum"),
    TEAL(Color(0xFF0D9488), Color(0xFF2DD4BF), "Бирюза", "Teal"),
    SLATE(Color(0xFF334155), Color(0xFF94A3B8), "Графит", "Slate"),
}

data class AppOverride(
    val packageName: String,
    val customLabel: String? = null,
    val customIconPath: String? = null,
)

data class HomeFolder(
    val id: String,
    val name: String,
    val page: Int = 0,
    val apps: List<String> = emptyList(),
)

data class PlacedWidget(
    val appWidgetId: Int,
    val page: Int = 0,
    val label: String = "Widget",
    val heightDp: Int = 140,
)

data class LauncherConfig(
    val lang: String = "ru",
    val themeMode: AccordeeMode = AccordeeMode.DARK,
    val accent: AccordeeAccent = AccordeeAccent.TEAL,
    val mask: IconMask = IconMask.SQUIRCLE,
    val gridCols: Int = 4,
    val gridRows: Int = 5,
    val showLabelsHome: Boolean = true,
    val showLabelsDock: Boolean = false,
    val showBadges: Boolean = true,
    val showBadgeCounts: Boolean = true,
    val dockMode: DockMode = DockMode.AUTO,
    val dockAutoWrapThreshold: Int = 6,
    val dockApps: List<String> = emptyList(),
    val pages: List<List<String>> = listOf(emptyList()),
    val folders: List<HomeFolder> = emptyList(),
    val widgets: List<PlacedWidget> = emptyList(),
    val hiddenApps: Set<String> = emptySet(),
    val overrides: Map<String, AppOverride> = emptyMap(),
    val githubToken: String = "",
)

data class InstalledApp(
    val packageName: String,
    val activityName: String,
    val systemLabel: String,
    val customLabel: String? = null,
    val customIconPath: String? = null,
) {
    val displayLabel: String
        get() = customLabel?.takeIf { it.isNotBlank() } ?: systemLabel
}

data class DockMetrics(
    val rows: Int,
    val columnsPerRow: Int,
    val iconSizeDp: Float,
    val horizontalGapDp: Float,
    val verticalGapDp: Float,
    val dockHeightDp: Float,
)
