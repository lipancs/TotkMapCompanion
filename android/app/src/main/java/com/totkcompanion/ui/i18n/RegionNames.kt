package com.totkcompanion.ui.i18n

import com.totkcompanion.domain.AppLanguage

private val regionZh = mapOf(
    "Akkala Highlands" to "阿卡莱高地",
    "Akkala Highlands Sky" to "阿卡莱高地天空",
    "Akkala Sea" to "阿卡莱海",
    "Akkala Sea Sky" to "阿卡莱海天空",
    "Central Hyrule Sky" to "中央海拉鲁天空",
    "Death Mountain" to "死亡之山",
    "Deep Akkala" to "深阿卡莱",
    "East Necluda" to "东内克鲁达",
    "East Necluda Sky" to "东内克鲁达天空",
    "Eldin Canyon" to "奥尔丁峡谷",
    "Eldin Canyon Sky" to "奥尔丁峡谷天空",
    "Eldin Mountains" to "奥尔丁山",
    "Faron Grasslands" to "费罗尼草原",
    "Faron Grasslands Sky" to "费罗尼草原天空",
    "Gerudo Desert" to "格鲁德沙漠",
    "Gerudo Highlands" to "格鲁德高地",
    "Gerudo Highlands Sky" to "格鲁德高地天空",
    "Great Hyrule Forest" to "海拉鲁大森林",
    "Great Hyrule Forest Sky" to "海拉鲁大森林天空",
    "Great Sky Island" to "初始空岛",
    "Hebra Mountains" to "海布拉山",
    "Hebra Mountains Sky" to "海布拉山天空",
    "Hyrule Field" to "海拉鲁平原",
    "Hyrule Ridge" to "海拉鲁岭",
    "Hyrule Ridge Sky" to "海拉鲁岭天空",
    "Lake Hylia" to "海利亚湖",
    "Lanayru Great Spring" to "拉聂尔大泉水",
    "Lanayru Great Spring Sky" to "拉聂尔大泉水天空",
    "Lanayru Sea Sky" to "拉聂尔海天空",
    "Lanayru Wetlands" to "拉聂尔湿地",
    "Mount Lanayru" to "拉聂尔山",
    "Necluda Sea" to "内克鲁达海",
    "Tabantha Frontier" to "塔邦挞边境",
    "Tabantha Frontier Sky" to "塔邦挞边境天空",
    "West Necluda" to "西内克鲁达",
    "West Necluda Sky" to "西内克鲁达天空",
)

fun localizeRegion(region: String?, language: AppLanguage): String? {
    if (region.isNullOrBlank()) return region
    if (language != AppLanguage.EN) return regionZh[region] ?: region
    return region
}
