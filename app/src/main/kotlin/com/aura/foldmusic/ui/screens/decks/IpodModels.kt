package com.aura.foldmusic.ui.screens.decks

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sqrt

/** How the front of the iPod is made; decides shading and texture. */
enum class IpodMaterial { ACRYLIC, ANODIZED_FLAT, ANODIZED_TUBE }

/** How the controls are laid out. */
enum class IpodControls { RING_BUTTONS, BUTTON_ROW, CLICK_WHEEL }

/** One finish of one generation. The first ones of each are the real thing; the darker and odder ones are Aura's own. */
class IpodSkin(
    val id: String,
    val title: String,
    val body: Color,
    val wheel: Color,
    val legend: Color,
    val center: Color
) {
    val era: IpodEra get() = IpodEra.entries.first { this in it.skins }
    val isDark: Boolean get() = body.red * 0.3f + body.green * 0.59f + body.blue * 0.11f < 0.35f

    companion object {
        val all: List<IpodSkin> get() = IpodEra.entries.flatMap { it.skins }
        fun byId(id: String): IpodSkin = all.firstOrNull { it.id == id } ?: IpodEra.CLASSIC.skins.first()
    }
}

/**
 * iPod generations. Widths are fractions of the body width. The Fold 8 cover screen (10:16) is almost
 * exactly the shape of a full-size iPod (61.8 x 103.5 mm), so the whole screen is the front of the iPod.
 */
enum class IpodEra(
    val title: String,
    val year: String,
    val material: IpodMaterial,
    val controls: IpodControls,
    val colorScreen: Boolean,
    val screenWidth: Float,
    val wheelWidth: Float,
    val lcdPaper: Color,
    val skins: List<IpodSkin>,
    /** Height of the screen for a width of 1, and how many units wide its canvas is. */
    val screenRatio: Float = 0.76f,
    val canvas: Float = 320f
) {
    ORIGINAL(
        "Original iPod", "2001", IpodMaterial.ACRYLIC, IpodControls.RING_BUTTONS, false, 0.80f, 0.73f, Color(0xFFC3CDC4),
        listOf(
            IpodSkin("original_white", "White", Color(0xFFF6F6F3), Color(0xFFEDEDEA), Color(0xFF8C8F92), Color(0xFFF5F5F2)),
            IpodSkin("original_black", "Black", Color(0xFF17181A), Color(0xFF242629), Color(0xFFC9CCD0), Color(0xFF1C1D20)),
            IpodSkin("original_midnight", "Midnight blue", Color(0xFF16233F), Color(0xFF20325A), Color(0xFFC9D5EC), Color(0xFF182848)),
            IpodSkin("original_cherry", "Cherry", Color(0xFFA3162A), Color(0xFFF3EFEC), Color(0xFF8C8F92), Color(0xFFF5F2F0)),
            IpodSkin("original_mint", "Mint", Color(0xFFBFE3D0), Color(0xFFF4F6F3), Color(0xFF7D9388), Color(0xFFF5F7F5))
        )
    ),
    TOUCH(
        "Third generation", "2003", IpodMaterial.ACRYLIC, IpodControls.BUTTON_ROW, false, 0.78f, 0.56f, Color(0xFFC9DBE6),
        listOf(
            IpodSkin("touch_white", "White, red glow", Color(0xFFF7F7F5), Color(0xFFE6E7E8), Color(0xFFFF5A2E), Color(0xFFF7F7F5)),
            IpodSkin("touch_black", "Black, red glow", Color(0xFF141517), Color(0xFF27292D), Color(0xFFFF5A2E), Color(0xFF17181A)),
            IpodSkin("touch_blue", "Black, blue glow", Color(0xFF101318), Color(0xFF232830), Color(0xFF4FC3FF), Color(0xFF13171D)),
            IpodSkin("touch_forest", "Dark green, amber glow", Color(0xFF12332A), Color(0xFF1D4739), Color(0xFFFFB648), Color(0xFF153A30))
        )
    ),
    MINI(
        "iPod mini", "2004", IpodMaterial.ANODIZED_TUBE, IpodControls.CLICK_WHEEL, false, 0.74f, 0.62f, Color(0xFFCBD3CC),
        listOf(
            IpodSkin("mini_silver", "Silver", Color(0xFFC9CCD0), Color(0xFFECEDEE), Color(0xFF8B9096), Color(0xFFC9CCD0)),
            IpodSkin("mini_gold", "Gold", Color(0xFFD3C08C), Color(0xFFEDEBE4), Color(0xFFB59B55), Color(0xFFD3C08C)),
            IpodSkin("mini_blue", "Blue", Color(0xFF7FB2D0), Color(0xFFEBEEF0), Color(0xFF4F8FB4), Color(0xFF7FB2D0)),
            IpodSkin("mini_green", "Green", Color(0xFFA9C878), Color(0xFFEDEFE8), Color(0xFF7DA444), Color(0xFFA9C878)),
            IpodSkin("mini_pink", "Pink", Color(0xFFE39DB5), Color(0xFFF1ECEE), Color(0xFFC9708E), Color(0xFFE39DB5)),
            IpodSkin("mini_black", "Black", Color(0xFF26282C), Color(0xFF141517), Color(0xFFC9CDD3), Color(0xFF2A2C31)),
            IpodSkin("mini_graphite", "Graphite", Color(0xFF5B6068), Color(0xFF2A2C30), Color(0xFFD3D7DD), Color(0xFF5B6068)),
            IpodSkin("mini_purple", "Purple", Color(0xFF8E78B8), Color(0xFFEFECF3), Color(0xFF7A62A8), Color(0xFF8E78B8)),
            IpodSkin("mini_red", "Red", Color(0xFFB3202E), Color(0xFFF1ECEC), Color(0xFFA0303B), Color(0xFFB3202E))
        )
    ),
    VIDEO(
        "iPod video", "2005", IpodMaterial.ACRYLIC, IpodControls.CLICK_WHEEL, true, 0.87f, 0.62f, Color(0xFFF7F9FC),
        listOf(
            IpodSkin("video_white", "White", Color(0xFFF7F7F5), Color(0xFFB4B9C0), Color(0xFFFFFFFF), Color(0xFFF7F7F5)),
            IpodSkin("video_black", "Black", Color(0xFF0F1012), Color(0xFF2B2D31), Color(0xFFD9DCE0), Color(0xFF0F1012)),
            IpodSkin("video_u2", "Black and red", Color(0xFF0E0E10), Color(0xFFC3121F), Color(0xFFF7E9EA), Color(0xFF0E0E10)),
            IpodSkin("video_stealth", "All black", Color(0xFF0A0B0C), Color(0xFF141517), Color(0xFF6A7078), Color(0xFF0A0B0C)),
            IpodSkin("video_midnight", "Midnight blue", Color(0xFF14213D), Color(0xFF22365F), Color(0xFFD5E0F4), Color(0xFF14213D)),
            IpodSkin("video_forest", "Dark green", Color(0xFF12382B), Color(0xFF1D5040), Color(0xFFD5EADF), Color(0xFF12382B))
        )
    ),
    CLASSIC(
        "iPod classic", "2007", IpodMaterial.ANODIZED_FLAT, IpodControls.CLICK_WHEEL, true, 0.87f, 0.62f, Color(0xFFF7F9FC),
        listOf(
            IpodSkin("classic_silver", "Silver", Color(0xFFCDD0D4), Color(0xFFF5F6F7), Color(0xFF80858C), Color(0xFFC6C9CE)),
            IpodSkin("classic_black", "Black", Color(0xFF34363B), Color(0xFF17181A), Color(0xFFDADDE2), Color(0xFF393B40)),
            IpodSkin("classic_stealth", "All black", Color(0xFF1A1B1D), Color(0xFF101113), Color(0xFF747A83), Color(0xFF1D1E21)),
            IpodSkin("classic_midnight", "Midnight blue", Color(0xFF22304D), Color(0xFF141D30), Color(0xFFD3DCEC), Color(0xFF26365A)),
            IpodSkin("classic_green", "Dark green", Color(0xFF27443A), Color(0xFF162A23), Color(0xFFD3E4DB), Color(0xFF2B4B40)),
            IpodSkin("classic_burgundy", "Burgundy", Color(0xFF5A1F2D), Color(0xFF341019), Color(0xFFEBD3D8), Color(0xFF622233)),
            IpodSkin("classic_rose", "Rose gold", Color(0xFFD9A79A), Color(0xFFF7F1EE), Color(0xFF9A7168), Color(0xFFD9A79A)),
            IpodSkin("classic_gold", "Gold", Color(0xFFD8C08A), Color(0xFFFAF6EA), Color(0xFF94804D), Color(0xFFD8C08A))
        )
    ),
    NANO(
        "iPod nano", "2008", IpodMaterial.ANODIZED_TUBE, IpodControls.CLICK_WHEEL, true, 0.63f, 0.455f, Color(0xFFF7F9FC),
        listOf(
            IpodSkin("nano_purple", "Purple", Color(0xFF6D3FA8), Color(0xFFF4F4F6), Color(0xFF8E9197), Color(0xFF6D3FA8)),
            IpodSkin("nano_blue", "Blue", Color(0xFF1787C9), Color(0xFFF4F4F6), Color(0xFF8E9197), Color(0xFF1787C9)),
            IpodSkin("nano_green", "Green", Color(0xFF5BA829), Color(0xFFF4F4F6), Color(0xFF8E9197), Color(0xFF5BA829)),
            IpodSkin("nano_orange", "Orange", Color(0xFFEF7A1A), Color(0xFFF4F4F6), Color(0xFF8E9197), Color(0xFFEF7A1A)),
            IpodSkin("nano_pink", "Pink", Color(0xFFDD3C86), Color(0xFFF4F4F6), Color(0xFF8E9197), Color(0xFFDD3C86)),
            IpodSkin("nano_red", "Red", Color(0xFFBE1626), Color(0xFFF4F4F6), Color(0xFF8E9197), Color(0xFFBE1626)),
            IpodSkin("nano_black", "Black", Color(0xFF202124), Color(0xFF101113), Color(0xFFD0D4DA), Color(0xFF222326)),
            IpodSkin("nano_graphite", "Graphite", Color(0xFF555A62), Color(0xFF26282C), Color(0xFFD6DAE0), Color(0xFF555A62)),
            IpodSkin("nano_midnight", "Midnight blue", Color(0xFF1F3360), Color(0xFF121E3A), Color(0xFFD3DEF4), Color(0xFF1F3360)),
            IpodSkin("nano_silver", "Silver", Color(0xFFC8CCD1), Color(0xFFF4F4F6), Color(0xFF8E9197), Color(0xFFC8CCD1)),
            IpodSkin("nano_yellow", "Yellow", Color(0xFFF0C31A), Color(0xFFF4F4F6), Color(0xFF8E9197), Color(0xFFF0C31A)),
            IpodSkin("nano_teal", "Teal", Color(0xFF139A97), Color(0xFFF4F4F6), Color(0xFF8E9197), Color(0xFF139A97))
        ),
        screenRatio = 1.36f, canvas = 240f
    );

    /** Whether it shows color: the later ones always do, the first three unless you want them as they were. */
    fun inColor(oneColor: Boolean) = colorScreen || !oneColor
}

/**
 * Light falling on a curved metal body, from one side to the other. [round] is 1 for the nano, curved all the way
 * across, and 0 for the mini, flat in front with rounded sides. Worked out in many small steps, so no band shows.
 */
internal fun tubeLight(base: Color, round: Float): Array<Pair<Float, Color>> = Array(41) { i ->
    val x = i / 40f * 2 - 1
    val turn = (x * 0.90f * round + x * abs(x).pow(6) * 0.90f * (1 - round)).coerceIn(-0.98f, 0.98f)
    val away = 1 - sqrt(1 - turn * turn)
    val bright = base.red * 0.3f + base.green * 0.59f + base.blue * 0.11f
    val gleam = exp(-((turn + 0.30f) / 0.52f).pow(2)) * (0.10f + 0.14f * bright) * round
    i / 40f to base.darker(away * 0.50f).lighter(gleam)
}
