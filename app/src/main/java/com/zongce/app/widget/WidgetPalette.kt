// 快速录入和我的成果共用桌面色板，RemoteViews 无法直接读取 App 主题。
// tools/gen_widget_previews.py 也按名称读取以下色值，修改时需同步预览 XML。
package com.zongce.app.widget

import androidx.compose.ui.graphics.Color

object WidgetPalette {

    /** 卡片底 / 行底 */
    val Card = Color(0xFFFFFFFF)

    /** 主文字（名称 / 数字 / 箭头）——统一口径，旧值 #18202B 是历史漂移 */
    val Ink = Color(0xFF1B2430)

    /** 主色 */
    val Primary = Color(0xFF2D5F9A)

    /** 统计行和相册入口底色 */
    val StatTile = Color(0xFFDDEAFF)

    /** 次要文字（学年标签 / 副信息） */
    val SecondaryText = Color(0xFF5D6875)

    /** 分隔线 */
    val Divider = Color(0xFFE6EBF1)

    // 桌面组件使用固定白底，五育色点沿用组件选择器预览的配色。
    private val WUYU_LIGHT = mapOf(
        "德育" to Color(0xFF3B7DD8),
        "智育" to Color(0xFF7A5AF8),
        "体育" to Color(0xFF2FA36B),
        "美育" to Color(0xFFE0603C),
        "劳育" to Color(0xFFC9912A)
    )

    private val WUYU_FALLBACK = Color(0xFF8E8E93)

    /** 取某一育的色点颜色；未知/空的五育回落成灰色，不抛异常。 */
    fun wuyuColor(wuyu: String): Color = WUYU_LIGHT[wuyu] ?: WUYU_FALLBACK
}
