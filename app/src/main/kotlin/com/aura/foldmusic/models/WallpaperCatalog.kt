package com.aura.foldmusic.models

enum class WallpaperCategory(val title: String) {
    ALL("All"),
    DARK("Dark"),
    LIGHT("White & Light"),
    COSMIC("Cosmic"),
    NATURE("Nature"),
    ARCHITECTURE("Architecture"),
    CITY("City"),
    ABSTRACT("Abstract")
}

data class CuratedWallpaper(
    val id: String,
    val title: String,
    val category: WallpaperCategory,
    val photoId: String,
    val isLightTheme: Boolean = false
) {
    val imageUrl: String
        get() = "https://images.unsplash.com/$photoId?auto=format&fit=crop&w=2400&q=85"

    val thumbnailUrl: String
        get() = "https://images.unsplash.com/$photoId?auto=format&fit=crop&w=420&q=75"
}

object WallpaperCatalog {
    val all: List<CuratedWallpaper> = listOf(
        // Dark & Obsidian (11)
        CuratedWallpaper("dark_obsidian", "Obsidian Peaks", WallpaperCategory.DARK, "photo-1519681393784-d120267933ba"),
        CuratedWallpaper("dark_ocean", "Abyssal Tide", WallpaperCategory.DARK, "photo-1518837695005-2083093ee35b"),
        CuratedWallpaper("dark_monolith", "Noir Monolith", WallpaperCategory.DARK, "photo-1508739773434-c26b3d09e071"),
        CuratedWallpaper("dark_cyber", "Midnight Rain", WallpaperCategory.DARK, "photo-1519608487953-e999c86e7455"),
        CuratedWallpaper("dark_volcanic", "Dusk Shore", WallpaperCategory.DARK, "photo-1507525428034-b723cf961d3e"),
        CuratedWallpaper("dark_arch", "Shadow Concrete", WallpaperCategory.DARK, "photo-1513694203232-719a280e022f"),
        CuratedWallpaper("dark_forest_night", "Midnight Forest", WallpaperCategory.DARK, "photo-1511497584788-876760111969"),
        CuratedWallpaper("dark_wave", "Obsidian Wave", WallpaperCategory.DARK, "photo-1505118380757-91f5f5632de0"),
        CuratedWallpaper("dark_peak2", "Shadow Ridge", WallpaperCategory.DARK, "photo-1464822759023-fed622ff2c3b"),
        CuratedWallpaper("dark_smoke", "Velvet Smoke", WallpaperCategory.DARK, "photo-1557683316-973673baf926"),
        CuratedWallpaper("dark_canyon", "Noir Valley", WallpaperCategory.DARK, "photo-1470071459604-3b5ec3a7fe05"),

        // White & Minimal Light (12)
        CuratedWallpaper("light_snow", "Alpine Mist", WallpaperCategory.LIGHT, "photo-1491002052546-bf38f186af56", true),
        CuratedWallpaper("light_glacier", "Glacier White", WallpaperCategory.LIGHT, "photo-1517299321609-52687d1bc55a", true),
        CuratedWallpaper("light_dune", "Ivory Dunes", WallpaperCategory.LIGHT, "photo-1509316975850-ff9c5deb0cd9", true),
        CuratedWallpaper("light_marble", "Carrara Silk", WallpaperCategory.LIGHT, "photo-1557682250-33bd709cbe85", true),
        CuratedWallpaper("light_clouds", "Pure Horizon", WallpaperCategory.LIGHT, "photo-1513002749550-c59d786b8e6c", true),
        CuratedWallpaper("light_arch", "White Geometry", WallpaperCategory.LIGHT, "photo-1486406146926-c627a92ad1ab", true),
        CuratedWallpaper("light_minimal", "Soft Daylight", WallpaperCategory.LIGHT, "photo-1507608616759-54f48f0af0ee", true),
        CuratedWallpaper("light_peaks", "Chalk Summit", WallpaperCategory.LIGHT, "photo-1483728642387-6c3bdd6c93e5", true),
        CuratedWallpaper("light_waves", "Alabaster Flow", WallpaperCategory.LIGHT, "photo-1558591710-4b4a1ae0f04d", true),
        CuratedWallpaper("light_stairs", "Ivory Steps", WallpaperCategory.LIGHT, "photo-1494438639946-1ebd1d20bf85", true),
        CuratedWallpaper("light_feather", "Cloud Whisper", WallpaperCategory.LIGHT, "photo-1517483000871-1dbf64a6e1c6", true),
        CuratedWallpaper("light_pastel", "Pearl Gradient", WallpaperCategory.LIGHT, "photo-1579546929518-9e396f3cc809", true),

        // Cosmic & Space (8)
        CuratedWallpaper("cosmic_aurora", "Northern Lights", WallpaperCategory.COSMIC, "photo-1531366936337-7c912a4589a7"),
        CuratedWallpaper("cosmic_milkyway", "Milky Way Ridge", WallpaperCategory.COSMIC, "photo-1462331940025-496dfbfc7564"),
        CuratedWallpaper("cosmic_nebula", "Deep Nebula", WallpaperCategory.COSMIC, "photo-1451187580459-43490279c0fa"),
        CuratedWallpaper("cosmic_moon", "Lunar Glow", WallpaperCategory.COSMIC, "photo-1532693322450-2cb5c511067d"),
        CuratedWallpaper("cosmic_stars2", "Starlight Pass", WallpaperCategory.COSMIC, "photo-1419242902214-272b3f66ee7a"),
        CuratedWallpaper("cosmic_earth", "Orbital Horizon", WallpaperCategory.COSMIC, "photo-1446776811953-b23d57bd21aa"),
        CuratedWallpaper("cosmic_eclipse", "Solar Ring", WallpaperCategory.COSMIC, "photo-1506703719100-a0f3a48c0f86"),
        CuratedWallpaper("cosmic_aurora2", "Arctic Curtain", WallpaperCategory.COSMIC, "photo-1483347756197-71ef80e95f73"),

        // Nature & Landscapes (8)
        CuratedWallpaper("nature_forest", "Misty Pines", WallpaperCategory.NATURE, "photo-1448375240586-882707db888b"),
        CuratedWallpaper("nature_sunset", "Golden Horizon", WallpaperCategory.NATURE, "photo-1495616811223-4d98c6e9c869"),
        CuratedWallpaper("nature_lake", "Mirror Alpine", WallpaperCategory.NATURE, "photo-1506744038136-46273834b3fb"),
        CuratedWallpaper("nature_cliff", "Coastal Fog", WallpaperCategory.NATURE, "photo-1501785888041-af3ef285b470"),
        CuratedWallpaper("nature_desert", "Amber Dunes", WallpaperCategory.NATURE, "photo-1473580044384-7ba9967e16a0"),
        CuratedWallpaper("nature_cherry", "Sakura Drift", WallpaperCategory.NATURE, "photo-1522383225653-ed111181a951"),
        CuratedWallpaper("nature_fjord", "Nordic Fjord", WallpaperCategory.NATURE, "photo-1469474968028-56623f02e42e"),
        CuratedWallpaper("nature_waterfall", "Emerald Mist", WallpaperCategory.NATURE, "photo-1433086966358-54859d0ed716"),

        // Architecture & Editorial (5)
        CuratedWallpaper("arch_spiral", "Spiral Atrium", WallpaperCategory.ARCHITECTURE, "photo-1511818966892-d7d671e672a2"),
        CuratedWallpaper("arch_glass", "Glass Facade", WallpaperCategory.ARCHITECTURE, "photo-1479839672679-a46483c0e7c8"),
        CuratedWallpaper("arch_lines", "Minimal Lines", WallpaperCategory.ARCHITECTURE, "photo-1487958449943-2429e8be8625"),
        CuratedWallpaper("arch_dome", "Oculus Shadow", WallpaperCategory.ARCHITECTURE, "photo-1503387762-592deb58ef4e"),
        CuratedWallpaper("arch_brutalist", "Brutalist Light", WallpaperCategory.ARCHITECTURE, "photo-1513694203232-719a280e022f"),

        // City & Neon Night (5)
        CuratedWallpaper("city_tokyo", "Tokyo Neon", WallpaperCategory.CITY, "photo-1503899036084-c55cdd92da26"),
        CuratedWallpaper("city_ny", "Skyline Dusk", WallpaperCategory.CITY, "photo-1477959858617-67f85cf4f1df"),
        CuratedWallpaper("city_rain", "Neon Reflection", WallpaperCategory.CITY, "photo-1514565131-fce0801e5785"),
        CuratedWallpaper("city_bridge", "Foggy Bridge", WallpaperCategory.CITY, "photo-1501594907352-04cda38ebc29"),
        CuratedWallpaper("city_seoul", "Midnight Metro", WallpaperCategory.CITY, "photo-1480714378408-67cf0d13bc1b"),

        // Abstract & 3D Glass (7)
        CuratedWallpaper("abstract_prism", "Iridescent Flow", WallpaperCategory.ABSTRACT, "photo-1550684848-fac1c5b4e853"),
        CuratedWallpaper("abstract_glass", "Chromatic Silk", WallpaperCategory.ABSTRACT, "photo-1618005182384-a83a8bd57fbe"),
        CuratedWallpaper("abstract_wave", "Liquid Chrome", WallpaperCategory.ABSTRACT, "photo-1614850523459-c2f4c699c52e"),
        CuratedWallpaper("abs_ribbon", "Velvet Ribbon", WallpaperCategory.ABSTRACT, "photo-1618005198919-d3d4b5a92ead"),
        CuratedWallpaper("abs_fluid", "Liquid Indigo", WallpaperCategory.ABSTRACT, "photo-1604076913837-52ab5629fba9"),
        CuratedWallpaper("abs_gold", "Molten Amber", WallpaperCategory.ABSTRACT, "photo-1579547621113-e4bb2a19bdd6"),
        CuratedWallpaper("abs_mono", "Monochrome Fold", WallpaperCategory.ABSTRACT, "photo-1550859492-d5da9d8e45f3")
    )

    fun wallpaper(id: String?): CuratedWallpaper? = all.firstOrNull { it.id == id }
}
