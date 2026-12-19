package com.xunji.note.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * 自绘的实心版底栏图标。
 *
 * Miuix 图标集里只有 NotesFill / FavoritesFill 有实心态，待办与「我的」没有；
 * 小米那套底栏是「选中实心、未选线框」，所以这里按 24×24 手绘两个实心形状补上。
 */
object XunjiBarIcons {

    /** 实心待办清单：三行「勾选点 + 横条」。 */
    val TasksFilled: ImageVector by lazy {
        build("TasksFilled") { addPath(
            pathData = listOf(
                // 三行横条
                "M9 4.2 h11.5 v2.6 h-11.5 z",
                "M9 10.7 h11.5 v2.6 h-11.5 z",
                "M9 17.2 h11.5 v2.6 h-11.5 z",
                // 三行勾选圆点（居中 4.2，半径 2.4）
                "M1.8 5.5 a2.4 2.4 0 1 1 4.8 0 a2.4 2.4 0 1 1 -4.8 0 z",
                "M1.8 12 a2.4 2.4 0 1 1 4.8 0 a2.4 2.4 0 1 1 -4.8 0 z",
                "M1.8 18.5 a2.4 2.4 0 1 1 4.8 0 a2.4 2.4 0 1 1 -4.8 0 z",
            ),
        ) }
    }

    /** 实心人物（「我的」）：头 + 肩。 */
    val ProfileFilled: ImageVector by lazy {
        build("ProfileFilled") { addPath(
            pathData = listOf(
                "M8 7.2 a4 4 0 1 1 8 0 a4 4 0 1 1 -8 0 z",
                "M4.2 19.6 c0 -4.2 3.5 -6.6 7.8 -6.6 c4.3 0 7.8 2.4 7.8 6.6 z",
            ),
        ) }
    }

    private inline fun build(
        name: String,
        crossinline block: androidx.compose.ui.graphics.vector.ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

    private fun ImageVector.Builder.addPath(pathData: List<String>) {
        val nodes = pathData.map { PathParser().parsePathString(it).toNodes() }
            .flatMap { it }
        addPath(
            pathData = nodes,
            fill = SolidColor(Color.Black),
            stroke = null,
        )
    }
}
