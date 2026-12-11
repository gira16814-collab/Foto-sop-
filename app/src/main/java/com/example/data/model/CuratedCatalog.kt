package com.example.data.model

object CuratedCatalog {

    val defaultCategories: List<CategoryItem> = listOf(
        CategoryItem("cat_apps_logo", "Apps Logo", "mobile app logo icon png", "https://picsum.photos/id/0/600/450", 1),
        CategoryItem("cat_games_logo", "Games Logo", "gaming app logo icon", "https://picsum.photos/id/96/600/450", 2),
        CategoryItem("cat_background", "Background", "hd background wallpaper", "https://picsum.photos/id/1015/600/450", 3),
        CategoryItem("cat_nature", "Nature", "nature landscape", "https://picsum.photos/id/10/600/450", 4),
        CategoryItem("cat_love", "Love", "romantic couple heart", "https://picsum.photos/id/1027/600/450", 5),
        CategoryItem("cat_sad", "Sad", "rainy moody solitude", "https://picsum.photos/id/1039/600/450", 6),
        CategoryItem("cat_motivation", "Motivation", "mountain summit sunrise", "https://picsum.photos/id/1018/600/450", 7),
        CategoryItem("cat_animals", "Animals", "wildlife animal", "https://picsum.photos/id/1025/600/450", 8),
        CategoryItem("cat_cars", "Cars", "sports car", "https://picsum.photos/id/111/600/450", 9),
        CategoryItem("cat_bikes", "Bikes", "motorcycle bicycle", "https://picsum.photos/id/146/600/450", 10),
        CategoryItem("cat_flowers", "Flowers", "blossom flowers", "https://picsum.photos/id/106/600/450", 11),
        CategoryItem("cat_technology", "Technology", "modern technology computer", "https://picsum.photos/id/1/600/450", 12),
        CategoryItem("cat_wallpapers", "Wallpapers", "scenic wallpaper", "https://picsum.photos/id/29/600/450", 13),
        CategoryItem("cat_islamic", "Islamic", "mosque islamic architecture", "https://picsum.photos/id/1040/600/450", 14),
        CategoryItem("cat_festival", "Festival", "lantern festival celebration", "https://picsum.photos/id/1047/600/450", 15),
        CategoryItem("cat_hd_background", "HD Background", "minimal gradient texture", "https://picsum.photos/id/1016/600/450", 16),
        CategoryItem("cat_abstract", "Abstract", "abstract art light", "https://picsum.photos/id/1069/600/450", 17),
        CategoryItem("cat_space", "Space", "galaxy nebula night sky", "https://picsum.photos/id/1022/600/450", 18),
        CategoryItem("cat_travel", "Travel", "travel destination coast", "https://picsum.photos/id/1036/600/450", 19),
        CategoryItem("cat_architecture", "Architecture", "modern building architecture", "https://picsum.photos/id/1031/600/450", 20),
        CategoryItem("cat_sports", "Sports", "athlete stadium sport", "https://picsum.photos/id/1058/600/450", 21)
    )

    val popularSearchSuggestions: List<String> = listOf(
        "Apps Logo",
        "Games App Logo",
        "Background Photo",
        "3D Background",
        "Gaming Logo",
        "PUBG Logo",
        "Free Fire Logo",
        "WhatsApp Icon",
        "Neon Background",
        "Nature",
        "Love",
        "Sad",
        "Cars",
        "Bikes",
        "Flowers",
        "Animals",
        "Islamic",
        "Motivation",
        "HD Wallpapers",
        "4K Wallpapers",
        "Space",
        "Architecture"
    )
}
