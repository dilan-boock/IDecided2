package zenn.dilan.idecided.model

import android.content.Context
import zenn.dilan.idecided.R
import zenn.dilan.idecided.model.Tools.TOOL_DND
import zenn.dilan.idecided.model.Tools.TOOL_FORTUNA
import zenn.dilan.idecided.model.Tools.TOOL_LIST
import zenn.dilan.idecided.model.Tools.TOOL_MONEY
import zenn.dilan.idecided.model.Tools.TOOL_QUADRAT
import zenn.dilan.idecided.model.Tools.TOOL_TARO

object Tarot {
    data class Card(val index: Int, val titleRes: Int, val uprightRes: Int, val reversedRes: Int, val imageRes: Int)

    val cards = listOf(
        Card(1, R.string.taroH1, R.string.taro1, R.string.taro1M, R.drawable.chariot),
        Card(2, R.string.taroH2, R.string.taro2, R.string.taro2M, R.drawable.court),
        Card(3, R.string.taroH3, R.string.taro3, R.string.taro3M, R.drawable.death),
        Card(4, R.string.taroH4, R.string.taro4, R.string.taro4M, R.drawable.devil),
        Card(5, R.string.taroH5, R.string.taro5, R.string.taro5M, R.drawable.empreror),
        Card(6, R.string.taroH6, R.string.taro6, R.string.taro6M, R.drawable.empress),
        Card(7, R.string.taroH7, R.string.taro7, R.string.taro7M, R.drawable.fortuna),
        Card(8, R.string.taroH8, R.string.taro8, R.string.taro8M, R.drawable.hanged),
        Card(9, R.string.taroH9, R.string.taro9, R.string.taro9M, R.drawable.hermit),
        Card(10, R.string.taroH10, R.string.taro10, R.string.taro10M, R.drawable.jester),
        Card(11, R.string.taroH11, R.string.taro11, R.string.taro11M, R.drawable.justice),
        Card(12, R.string.taroH12, R.string.taro12, R.string.taro12M, R.drawable.lovers),
        Card(13, R.string.taroH13, R.string.taro13, R.string.taro13M, R.drawable.magik),
        Card(14, R.string.taroH14, R.string.taro14, R.string.taro14M, R.drawable.moderation),
        Card(15, R.string.taroH15, R.string.taro15, R.string.taro15M, R.drawable.moon),
        Card(16, R.string.taroH16, R.string.taro16, R.string.taro16M, R.drawable.sonne),
        Card(17, R.string.taroH17, R.string.taro17, R.string.taro17M, R.drawable.power),
        Card(18, R.string.taroH18, R.string.taro18, R.string.taro18M, R.drawable.priest),
        Card(19, R.string.taroH19, R.string.taro19, R.string.taro19M, R.drawable.priestess),
        Card(20, R.string.taroH20, R.string.taro20, R.string.taro20M, R.drawable.star),
        Card(21, R.string.taroH21, R.string.taro21, R.string.taro21M, R.drawable.tower),
        Card(22, R.string.taroH22, R.string.taro22, R.string.taro22M, R.drawable.world)
    )

    fun byIndex(index: Int): Card = cards[(index - 1).coerceIn(0, cards.size - 1)]
}

object ToolMeta {
    data class Meta(val key: String, val kindRes: Int, val nameRes: Int, val shortRes: Int, val glyph: String)
    val list = listOf(
        Meta(TOOL_QUADRAT, R.string.kind_think, R.string.but1, R.string.short_quadrat, "\u25A6"),
        Meta(TOOL_LIST, R.string.kind_think, R.string.but2, R.string.short_list, "\u2696"),
        Meta(TOOL_MONEY, R.string.kind_chance, R.string.but3, R.string.short_money, "\u25CE"),
        Meta(TOOL_FORTUNA, R.string.kind_fate, R.string.but4, R.string.short_fortuna, "\u25CD"),
        Meta(TOOL_TARO, R.string.kind_fate, R.string.but5, R.string.short_taro, "\u2727"),
        Meta(TOOL_DND, R.string.kind_chance, R.string.but6, R.string.short_dnd, "\u2B22")
    )


    fun of(key: String): Meta = list.firstOrNull { it.key == key } ?: list[0]
    /** SQL-условие для фильтра ленты: «обдумать / случай / судьба». */
    fun forKind(context: Context, kind: Int): String = when (kind) {
        Tools.KIND_THINK -> "'$TOOL_QUADRAT','$TOOL_LIST'"
        Tools.KIND_CHANCE -> "'$TOOL_MONEY','$TOOL_DND'"
        else -> "'$TOOL_TARO','$TOOL_FORTUNA'"
    }
}
