package com.aura.foldmusic.ui.screens.decks

import androidx.compose.ui.graphics.Color

/** How the front of the iPod is made; decides shading and texture. */
enum class IpodMaterial { ACRYLIC, ANODIZED_FLAT, ANODIZED_TUBE }

/** How the controls are laid out. */
enum class IpodControls { RING_BUTTONS, BUTTON_ROW, CLICK_WHEEL }

/** One finish of one generation. */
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
        listOf(IpodSkin("original_white", "White", Color(0xFFF6F6F3), Color(0xFFEDEDEA), Color(0xFF8C8F92), Color(0xFFF5F5F2)))
    ),
    TOUCH(
        "Third generation", "2003", IpodMaterial.ACRYLIC, IpodControls.BUTTON_ROW, false, 0.78f, 0.56f, Color(0xFFC9DBE6),
        listOf(IpodSkin("touch_white", "White, red glow", Color(0xFFF7F7F5), Color(0xFFE6E7E8), Color(0xFFFF5A2E), Color(0xFFF7F7F5)))
    ),
    MINI(
        "iPod mini", "2004", IpodMaterial.ANODIZED_TUBE, IpodControls.CLICK_WHEEL, false, 0.74f, 0.62f, Color(0xFFCBD3CC),
        listOf(
            IpodSkin("mini_silver", "Silver", Color(0xFFC9CCD0), Color(0xFFECEDEE), Color(0xFF8B9096), Color(0xFFC9CCD0)),
            IpodSkin("mini_gold", "Gold", Color(0xFFD3C08C), Color(0xFFEDEBE4), Color(0xFFB59B55), Color(0xFFD3C08C)),
            IpodSkin("mini_blue", "Blue", Color(0xFF7FB2D0), Color(0xFFEBEEF0), Color(0xFF4F8FB4), Color(0xFF7FB2D0)),
            IpodSkin("mini_green", "Green", Color(0xFFA9C878), Color(0xFFEDEFE8), Color(0xFF7DA444), Color(0xFFA9C878)),
            IpodSkin("mini_pink", "Pink", Color(0xFFE39DB5), Color(0xFFF1ECEE), Color(0xFFC9708E), Color(0xFFE39DB5))
        )
    ),
    VIDEO(
        "iPod video", "2005", IpodMaterial.ACRYLIC, IpodControls.CLICK_WHEEL, true, 0.87f, 0.62f, Color(0xFFF7F9FC),
        listOf(
            IpodSkin("video_white", "White", Color(0xFFF7F7F5), Color(0xFFB4B9C0), Color(0xFFFFFFFF), Color(0xFFF7F7F5)),
            IpodSkin("video_black", "Black", Color(0xFF0F1012), Color(0xFF2B2D31), Color(0xFFD9DCE0), Color(0xFF0F1012)),
            IpodSkin("video_u2", "Black and red", Color(0xFF0E0E10), Color(0xFFC3121F), Color(0xFFF7E9EA), Color(0xFF0E0E10))
        )
    ),
    CLASSIC(
        "iPod classic", "2007", IpodMaterial.ANODIZED_FLAT, IpodControls.CLICK_WHEEL, true, 0.87f, 0.62f, Color(0xFFF7F9FC),
        listOf(
            IpodSkin("classic_silver", "Silver", Color(0xFFCDD0D4), Color(0xFFF5F6F7), Color(0xFF80858C), Color(0xFFC6C9CE)),
            IpodSkin("classic_black", "Black", Color(0xFF34363B), Color(0xFF17181A), Color(0xFFDADDE2), Color(0xFF393B40))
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
            IpodSkin("nano_red", "Red", Color(0xFFBE1626), Color(0xFFF4F4F6), Color(0xFF8E9197), Color(0xFFBE1626))
        ),
        screenRatio = 1.36f, canvas = 240f
    )
}
