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
        CuratedWallpaper("dark_obsidian", "Milky Way Peaks", WallpaperCategory.COSMIC, "photo-1519681393784-d120267933ba"),
        CuratedWallpaper("dark_ocean", "Open Water", WallpaperCategory.NATURE, "photo-1518837695005-2083093ee35b"),
        CuratedWallpaper("dark_monolith", "Alpenglow", WallpaperCategory.NATURE, "photo-1508739773434-c26b3d09e071"),
        CuratedWallpaper("dark_cyber", "Purple Street", WallpaperCategory.DARK, "photo-1519608487953-e999c86e7455"),
        CuratedWallpaper("dark_volcanic", "Beach Sunrise", WallpaperCategory.NATURE, "photo-1507525428034-b723cf961d3e"),
        CuratedWallpaper("dark_forest_night", "Evening Pines", WallpaperCategory.DARK, "photo-1511497584788-876760111969"),
        CuratedWallpaper("dark_wave", "Shoreline", WallpaperCategory.NATURE, "photo-1505118380757-91f5f5632de0"),
        CuratedWallpaper("dark_peak2", "Mountain Lake", WallpaperCategory.NATURE, "photo-1464822759023-fed622ff2c3b"),
        CuratedWallpaper("dark_smoke", "Teal to Indigo", WallpaperCategory.DARK, "photo-1557683316-973673baf926"),
        CuratedWallpaper("dark_canyon", "Green Highlands", WallpaperCategory.NATURE, "photo-1470071459604-3b5ec3a7fe05"),

        // White & Minimal Light (12)
        CuratedWallpaper("light_snow", "Snowy Lake", WallpaperCategory.LIGHT, "photo-1491002052546-bf38f186af56", true),
        CuratedWallpaper("light_glacier", "Winter Cabin", WallpaperCategory.LIGHT, "photo-1517299321609-52687d1bc55a", true),
        CuratedWallpaper("light_dune", "Foggy Treetops", WallpaperCategory.LIGHT, "photo-1509316975850-ff9c5deb0cd9", true),
        CuratedWallpaper("light_marble", "Violet Fade", WallpaperCategory.ABSTRACT, "photo-1557682250-33bd709cbe85", true),
        CuratedWallpaper("light_clouds", "Above the Clouds", WallpaperCategory.LIGHT, "photo-1513002749550-c59d786b8e6c", true),
        CuratedWallpaper("light_arch", "Looking Up", WallpaperCategory.ARCHITECTURE, "photo-1486406146926-c627a92ad1ab", true),
        CuratedWallpaper("light_minimal", "Hot Air Balloons", WallpaperCategory.LIGHT, "photo-1507608616759-54f48f0af0ee", true),
        CuratedWallpaper("light_peaks", "Quiet Summit", WallpaperCategory.DARK, "photo-1483728642387-6c3bdd6c93e5", true),
        CuratedWallpaper("light_waves", "White Folds", WallpaperCategory.LIGHT, "photo-1558591710-4b4a1ae0f04d", true),
        CuratedWallpaper("light_stairs", "Reading Lamp", WallpaperCategory.LIGHT, "photo-1494438639946-1ebd1d20bf85", true),
        CuratedWallpaper("light_feather", "Blue Clouds", WallpaperCategory.LIGHT, "photo-1517483000871-1dbf64a6e1c6", true),
        CuratedWallpaper("light_pastel", "Rainbow Fade", WallpaperCategory.LIGHT, "photo-1579546929518-9e396f3cc809", true),

        // Cosmic & Space (8)
        CuratedWallpaper("cosmic_aurora", "Northern Lights", WallpaperCategory.COSMIC, "photo-1531366936337-7c912a4589a7"),
        CuratedWallpaper("cosmic_milkyway", "Bubble Nebula", WallpaperCategory.COSMIC, "photo-1462331940025-496dfbfc7564"),
        CuratedWallpaper("cosmic_nebula", "Earth at Night", WallpaperCategory.COSMIC, "photo-1451187580459-43490279c0fa"),
        CuratedWallpaper("cosmic_moon", "Full Moon", WallpaperCategory.COSMIC, "photo-1532693322450-2cb5c511067d"),
        CuratedWallpaper("cosmic_stars2", "Shooting Star", WallpaperCategory.COSMIC, "photo-1419242902214-272b3f66ee7a"),
        CuratedWallpaper("cosmic_earth", "Earth from Orbit", WallpaperCategory.COSMIC, "photo-1446776811953-b23d57bd21aa"),
        CuratedWallpaper("cosmic_eclipse", "Andromeda", WallpaperCategory.COSMIC, "photo-1506703719100-a0f3a48c0f86"),
        CuratedWallpaper("cosmic_aurora2", "Green Aurora", WallpaperCategory.COSMIC, "photo-1483347756197-71ef80e95f73"),

        // Nature & Landscapes (8)
        CuratedWallpaper("nature_forest", "Deep Forest", WallpaperCategory.DARK, "photo-1448375240586-882707db888b"),
        CuratedWallpaper("nature_sunset", "Sunset Pier", WallpaperCategory.NATURE, "photo-1495616811223-4d98c6e9c869"),
        CuratedWallpaper("nature_lake", "Yosemite Dawn", WallpaperCategory.NATURE, "photo-1506744038136-46273834b3fb"),
        CuratedWallpaper("nature_cliff", "Turquoise Lake", WallpaperCategory.NATURE, "photo-1501785888041-af3ef285b470"),
        CuratedWallpaper("nature_desert", "Desert Dunes", WallpaperCategory.NATURE, "photo-1473580044384-7ba9967e16a0"),
        CuratedWallpaper("nature_cherry", "Cherry Blossom", WallpaperCategory.NATURE, "photo-1522383225653-ed111181a951"),
        CuratedWallpaper("nature_fjord", "Hazy Hills", WallpaperCategory.DARK, "photo-1469474968028-56623f02e42e"),
        CuratedWallpaper("nature_waterfall", "Waterfall Bridge", WallpaperCategory.NATURE, "photo-1433086966358-54859d0ed716"),

        // Architecture & Editorial (5)
        CuratedWallpaper("arch_spiral", "Glass Towers", WallpaperCategory.ARCHITECTURE, "photo-1511818966892-d7d671e672a2"),
        CuratedWallpaper("arch_glass", "White Facade", WallpaperCategory.ARCHITECTURE, "photo-1479839672679-a46483c0e7c8"),
        CuratedWallpaper("arch_lines", "Sharp Angles", WallpaperCategory.ARCHITECTURE, "photo-1487958449943-2429e8be8625"),

        // City & Neon Night (5)
        CuratedWallpaper("city_tokyo", "Tokyo Neon", WallpaperCategory.CITY, "photo-1503899036084-c55cdd92da26"),
        CuratedWallpaper("city_ny", "Chicago Evening", WallpaperCategory.CITY, "photo-1477959858617-67f85cf4f1df"),
        CuratedWallpaper("city_rain", "Manhattan Blue", WallpaperCategory.CITY, "photo-1514565131-fce0801e5785"),
        CuratedWallpaper("city_bridge", "Golden Gate", WallpaperCategory.CITY, "photo-1501594907352-04cda38ebc29"),
        CuratedWallpaper("city_seoul", "New York Morning", WallpaperCategory.CITY, "photo-1480714378408-67cf0d13bc1b"),

        // Abstract & 3D Glass (7)
        CuratedWallpaper("abstract_prism", "Oil and Water", WallpaperCategory.ABSTRACT, "photo-1550684848-fac1c5b4e853"),
        CuratedWallpaper("abstract_glass", "Flowing Ribbons", WallpaperCategory.ABSTRACT, "photo-1618005182384-a83a8bd57fbe"),
        CuratedWallpaper("abstract_wave", "Red and Blue Glow", WallpaperCategory.DARK, "photo-1614850523459-c2f4c699c52e"),
        CuratedWallpaper("abs_ribbon", "Soft Sphere", WallpaperCategory.ABSTRACT, "photo-1618005198919-d3d4b5a92ead"),
        CuratedWallpaper("abs_fluid", "Hot Streaks", WallpaperCategory.ABSTRACT, "photo-1604076913837-52ab5629fba9"),
        CuratedWallpaper("abs_gold", "Neon Blocks", WallpaperCategory.ABSTRACT, "photo-1579547621113-e4bb2a19bdd6"),
        CuratedWallpaper("abs_mono", "Color Haze", WallpaperCategory.ABSTRACT, "photo-1550859492-d5da9d8e45f3")
    )

    fun wallpaper(id: String?): CuratedWallpaper? = all.firstOrNull { it.id == id }
}
