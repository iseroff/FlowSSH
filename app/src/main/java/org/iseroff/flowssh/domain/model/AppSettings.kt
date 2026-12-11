package org.iseroff.flowssh.domain.model

enum class ThemeMode(val labelRu: String) {
    SYSTEM("Системная"),
    DARK("Тёмная"),
    LIGHT("Светлая")
}

enum class AppAccentColor(val labelRu: String) {
    MONET("Monet"),
    TEAL("Бирюзовый"),
    INDIGO("Индиго"),
    COBALT("Кобальт"),
    SKY("Небесный"),
    EMERALD("Изумруд"),
    ROSE("Розовый"),
    AMBER("Янтарный")
}

enum class MotionStyle(val labelRu: String) {
    EXPRESSIVE("Выразительная"),
    STANDARD("Стандартная"),
    REDUCED("Минимум анимаций")
}

enum class TerminalTheme(val labelRu: String) {
    FLOW_DARK("Flow Dark"),
    DRACULA("Dracula"),
    NORD("Nord"),
    SOLARIZED_DARK("Solarized Dark"),
    LIGHT("Светлая")
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoledBlack: Boolean = false,
    val accentColor: AppAccentColor = AppAccentColor.MONET,
    val motionStyle: MotionStyle = MotionStyle.EXPRESSIVE,
    val hapticsEnabled: Boolean = true,
    val terminalTheme: TerminalTheme = TerminalTheme.FLOW_DARK,
    val defaultTerminalFontSizeSp: Int = DEFAULT_FONT_SIZE_SP
) {
    companion object {
        const val MIN_FONT_SIZE_SP = 8
        const val MAX_FONT_SIZE_SP = 22
        const val DEFAULT_FONT_SIZE_SP = 12
    }
}
