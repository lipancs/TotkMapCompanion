package com.totkcompanion.domain

enum class PoiGroup(val key: String, val label: String, val labelEn: String) {
    COLLECTIBLE("collectible", "收集品", "Collectibles"),
    LOCATION("location", "地点", "Locations"),
    SERVICE("service", "服务与商店", "Services & Shops"),
    MONSTER("monster", "怪物与 Boss", "Monsters & Bosses"),
    OTHER("other", "其他", "Other");

    fun label(language: AppLanguage): String =
        if (language == AppLanguage.EN) labelEn else label
}

enum class PoiCategory(
    val key: String,
    val label: String,
    val labelEn: String,
    val group: PoiGroup,
) {
    // 收集品
    SHRINE("shrine", "神庙", "Shrine", PoiGroup.COLLECTIBLE),
    KOROK("korok", "呀哈哈", "Korok Seed", PoiGroup.COLLECTIBLE),
    LIGHTROOT("lightroot", "破魔之根", "Lightroot", PoiGroup.COLLECTIBLE),
    CHEST("chest", "宝箱", "Treasure Chest", PoiGroup.COLLECTIBLE),
    ARMOR("armor", "服装", "Armor", PoiGroup.COLLECTIBLE),
    UNIQUE_WEAPON("unique_weapon", "独特武器", "Unique Weapon", PoiGroup.COLLECTIBLE),
    SAGE_WILL("sage_will", "贤者遗志", "Sage's Will", PoiGroup.COLLECTIBLE),
    OLD_MAP("old_map", "旧地图", "Old Map", PoiGroup.COLLECTIBLE),
    YIGA_SCHEMATIC("yiga_schematic", "依盖队设计图", "Yiga Schematic", PoiGroup.COLLECTIBLE),
    DRAGON_TEAR("dragon_tear", "龙之泪", "Dragon's Tear", PoiGroup.COLLECTIBLE),
    STONE_TABLET("stone_tablet", "石碑", "Stone Tablet", PoiGroup.COLLECTIBLE),
    LARGE_ZONAITE("large_zonaite", "大左纳乌矿", "Large Zonaite Deposit", PoiGroup.COLLECTIBLE),

    // 地点
    TOWER("tower", "鸟望台", "Skyview Tower", PoiGroup.LOCATION),
    CAVE("cave", "洞穴", "Cave", PoiGroup.LOCATION),
    CHASM("chasm", "深穴", "Chasm", PoiGroup.LOCATION),
    WELL("well", "井", "Well", PoiGroup.LOCATION),
    VILLAGE("village", "村庄", "Village", PoiGroup.LOCATION),
    STABLE("stable", "驿站", "Stable", PoiGroup.LOCATION),
    DUNGEON("dungeon", "地牢", "Dungeon", PoiGroup.LOCATION),
    TECH_LAB("tech_lab", "研究所", "Tech Lab", PoiGroup.LOCATION),
    GODDESS_STATUE("goddess_statue", "女神像", "Goddess Statue", PoiGroup.LOCATION),
    COOKING_POT("cooking_pot", "烹饪锅", "Cooking Pot", PoiGroup.LOCATION),
    CHERRY_TREE("cherry_tree", "樱花树", "Cherry Tree", PoiGroup.LOCATION),
    HUDSON_SIGN("hudson_sign", "哈德逊告示牌", "Hudson Sign", PoiGroup.LOCATION),
    KOLTIN_BALLOON("koltin_balloon", "科汀气球", "Koltin Balloon", PoiGroup.LOCATION),
    ASCEND_POINT("ascend_point", "通天术点", "Ascend Point", PoiGroup.LOCATION),
    OTHER_GATE("other_gate", "其他传送门", "Other Travel Gate", PoiGroup.LOCATION),

    // 服务与商店
    DISPENSER("dispenser", "装置制造机", "Device Dispenser", PoiGroup.SERVICE),
    INN("inn", "旅馆", "Inn", PoiGroup.SERVICE),
    GENERAL_STORE("general_store", "杂货店", "General Store", PoiGroup.SERVICE),
    ARMOR_SHOP("armor_shop", "防具店", "Armor Shop", PoiGroup.SERVICE),
    OTHER_SHOP("other_shop", "其他商店", "Other Shops", PoiGroup.SERVICE),
    BARGAINER("bargainer", "魔人像", "Bargainer Statue", PoiGroup.SERVICE),
    GREAT_FAIRY("great_fairy", "大妖精之泉", "Great Fairy", PoiGroup.SERVICE),

    // 怪物与 Boss
    HINOX("hinox", "西诺克斯", "Hinox", PoiGroup.MONSTER),
    STONE_TALUS("stone_talus", "岩石巨人", "Stone Talus", PoiGroup.MONSTER),
    GLEEOK("gleeok", "三头龙", "Gleeok", PoiGroup.MONSTER),
    LYNEL("lynel", "莱尼尔", "Lynel", PoiGroup.MONSTER),
    FLUX_CONSTRUCT("flux_construct", "方块魔像", "Flux Construct", PoiGroup.MONSTER),
    FROX("frox", "巨霸伽马", "Frox", PoiGroup.MONSTER),
    MOLDUGA("molduga", "莫尔德拉吉", "Molduga", PoiGroup.MONSTER),
    GLOOM_SPAWN("gloom_spawn", "瘴气之手", "Gloom Spawn", PoiGroup.MONSTER),
    DUNGEON_BOSS("dungeon_boss", "地牢 Boss", "Dungeon Boss", PoiGroup.MONSTER),

    OTHER("other", "其他", "Other", PoiGroup.OTHER);

    fun label(language: AppLanguage): String =
        if (language == AppLanguage.EN) labelEn else label

    companion object {
        fun fromKey(key: String?): PoiCategory =
            entries.firstOrNull { it.key == key } ?: OTHER

        val defaultVisible: Set<String> = setOf(
            SHRINE.key,
            KOROK.key,
            LIGHTROOT.key,
            TOWER.key,
            DISPENSER.key,
        )
    }
}

data class Poi(
    val id: String,
    val name: String,
    val nameZh: String,
    val category: PoiCategory,
    val layer: MapLayer,
    val x: Double,
    val z: Double,
    val y: Double?,
    val region: String?,
    val description: String?,
    val descriptionZh: String?,
    val source: String?,
) {
    fun displayName(language: AppLanguage): String =
        if (language == AppLanguage.EN) name else nameZh.ifBlank { name }

    fun displayDescription(language: AppLanguage): String? =
        if (language == AppLanguage.EN) description else descriptionZh ?: description
}

data class PoiProgress(
    val poiId: String,
    val completed: Boolean,
    val favorite: Boolean,
    val note: String?,
    val updatedAt: Long,
)

data class PoiWithProgress(
    val poi: Poi,
    val completed: Boolean = false,
    val favorite: Boolean = false,
    val note: String? = null,
)
