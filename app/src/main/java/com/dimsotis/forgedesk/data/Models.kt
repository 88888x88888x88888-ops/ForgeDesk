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

enum class GestureAction(val labelRu: String, val labelEn: String) {
    DRAWER("Все приложения", "App drawer"),
    SEARCH("Поиск", "Search"),
    NOTIFICATIONS("Шторка уведомлений", "Notifications"),
    HOME_MENU("Меню стола", "Home menu"),
    SETTINGS("Настройки", "Settings"),
    NONE("Нет", "None"),
}

enum class NativeWidgetKind(val labelRu: String, val labelEn: String) {
    CLOCK("Часы и дата", "Clock & Date"),
    CALENDAR("Мини-календарь", "Mini Calendar"),
    NOTES("Быстрая заметка", "Quick Note"),
    STACK("Стек виджетов (свайп)", "Widget Stack (swipe)"),
}

enum class DrawerViewMode { GRID, LIST }

enum class AppCategory(val labelRu: String, val labelEn: String) {
    ALL("Все", "All"),
    SOCIAL("Соцсети", "Social"),
    GAMES("Игры", "Games"),
    MEDIA("Медиа", "Media"),
    TOOLS("Инструменты", "Tools"),
    OTHER("Другое", "Other"),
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

data class NativeWidgetItem(
    val id: String,
    val page: Int = 0,
    val kind: NativeWidgetKind = NativeWidgetKind.CLOCK,
    val spanX: Int = 4,
    val heightDp: Int = 110,
)

data class LauncherConfig(
    val lang: String = "ru",
    val themeMode: AccordeeMode = AccordeeMode.DARK,
    val accent: AccordeeAccent = AccordeeAccent.TEAL,
    val mask: IconMask = IconMask.SQUIRCLE,
    val gridCols: Int = 4,
    val gridRows: Int = 5,
    val useSubGrid: Boolean = true,
    val showLabelsHome: Boolean = true,
    val showLabelsDock: Boolean = false,
    val showTopClock: Boolean = true,
    val lockLayout: Boolean = false,
    val showBadges: Boolean = true,
    val showBadgeCounts: Boolean = true,
    val oneHandedMode: Boolean = false,
    val drawerViewMode: DrawerViewMode = DrawerViewMode.GRID,
    val hiddenAppsPin: String = "",
    val dockMode: DockMode = DockMode.AUTO,
    val dockAutoWrapThreshold: Int = 6,
    val gestureSwipeUp: GestureAction = GestureAction.DRAWER,
    val gestureSwipeDown: GestureAction = GestureAction.NOTIFICATIONS,
    val gestureDoubleTap: GestureAction = GestureAction.SEARCH,
    val quickNote: String = "",
    val dockApps: List<String> = emptyList(),
    val pages: List<List<String>> = listOf(emptyList()),
    val folders: List<HomeFolder> = emptyList(),
    val widgets: List<PlacedWidget> = emptyList(),
    val nativeWidgets: List<NativeWidgetItem> = emptyList(),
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
