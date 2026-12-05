package zenn.dilan.idecided.model

object Tools {
    const val KIND_THINK = 0
    const val KIND_CHANCE = 1
    const val KIND_FATE = 2

    const val TOOL_QUADRAT = "quadrat"
    const val TOOL_LIST = "list"
    const val TOOL_MONEY = "money"
    const val TOOL_FORTUNA = "fortuna"
    const val TOOL_TARO = "taro"
    const val TOOL_DND = "dnd"
    const val TOOL_DAY_CARD = "day_card"
    const val TOOL_DAY_LUCK = "day_luck"

    fun kindOf(tool: String): Int = when (tool) {
        TOOL_QUADRAT, TOOL_LIST -> KIND_THINK
        TOOL_MONEY, TOOL_DND -> KIND_CHANCE
        else -> KIND_FATE
    }
}
