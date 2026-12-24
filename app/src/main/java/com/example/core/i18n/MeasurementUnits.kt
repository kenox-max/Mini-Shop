package com.example.core.i18n

data class LocalizedUnitSpec(
    val unitId: String,
    val nameEn: String,
    val nameAm: String,
    val nameOm: String,
    val symbol: String,
    val sortOrder: Int
) {
    fun localizedName(language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> nameEn
        AppLanguage.AMHARIC -> nameAm
        AppLanguage.AFAAN_OROMO -> nameOm
    }
}

object MeasurementUnitsCatalog {
    val defaultUnits: List<LocalizedUnitSpec> = listOf(
        LocalizedUnitSpec("piece", "Piece", "ፒስ", "Muraasa", "pcs", 1),
        LocalizedUnitSpec("kilogram", "Kilogram", "ኪሎ ግራም", "Kiiloo giraamii", "kg", 2),
        LocalizedUnitSpec("gram", "Gram", "ግራም", "Giraamii", "g", 3),
        LocalizedUnitSpec("liter", "Liter", "ሊትር", "Liitira", "L", 4),
        LocalizedUnitSpec("milliliter", "Milliliter", "ሚሊ ሊትር", "Miililiitira", "ml", 5),
        LocalizedUnitSpec("meter", "Meter", "ሜትር", "Meetira", "m", 6),
        LocalizedUnitSpec("package", "Package", "ፓኬጅ", "Paakeejii", "pack", 7),
        LocalizedUnitSpec("box", "Box", "ሳጥን", "Saanduqa", "box", 8),
        LocalizedUnitSpec("bottle", "Bottle", "ጠርሙስ", "Qaruuraa", "bottle", 9),
        LocalizedUnitSpec("bag", "Bag", "ከረጢት", "Qalqalloo", "bag", 10),
        LocalizedUnitSpec("carton", "Carton", "ካርቶን", "Kaartoonii", "carton", 11),
        LocalizedUnitSpec("dozen", "Dozen", "ደርዘን", "Darzanii", "dozen", 12),
        LocalizedUnitSpec("tin", "Tin", "ቆርቆሮ", "Qorqorroo", "tin", 13),
        LocalizedUnitSpec("roll", "Roll", "ጥቅል", "Maramaa", "roll", 14),
        LocalizedUnitSpec("pair", "Pair", "ጥንድ", "Cimdii", "pair", 15),
        LocalizedUnitSpec("sachet", "Sachet", "ትንሽ ፓኬት", "Paakeejii xiqqaa", "sachet", 16)
    )

    val defaultShopTypes: List<String> = listOf(
        "Grocery",
        "Supermarket",
        "Pharmacy",
        "Electronics",
        "Clothing",
        "Restaurant",
        "Cosmetics",
        "Hardware",
        "Bookshop / Stationery",
        "General Store",
        "Other"
    )

    private val aliasMap: Map<String, String> = mapOf(
        "pc" to "piece",
        "pcs" to "piece",
        "piece" to "piece",
        "pieces" to "piece",
        "ፒስ" to "piece",
        "muraasa" to "piece",
        "kg" to "kilogram",
        "kilo" to "kilogram",
        "kilogram" to "kilogram",
        "ኪሎ ግራም" to "kilogram",
        "kiiloo giraamii" to "kilogram",
        "g" to "gram",
        "gm" to "gram",
        "gram" to "gram",
        "ግራም" to "gram",
        "giraamii" to "gram",
        "l" to "liter",
        "ltr" to "liter",
        "liter" to "liter",
        "ሊትር" to "liter",
        "liitira" to "liter",
        "ml" to "milliliter",
        "milliliter" to "milliliter",
        "m" to "meter",
        "meter" to "meter",
        "ሜትር" to "meter",
        "meetira" to "meter",
        "pack" to "package",
        "pk" to "package",
        "pkg" to "package",
        "package" to "package",
        "ፓኬጅ" to "package",
        "paakeejii" to "package",
        "box" to "box",
        "ሳጥን" to "box",
        "saanduqa" to "box",
        "bottle" to "bottle",
        "btl" to "bottle",
        "ጠርሙስ" to "bottle",
        "qaruuraa" to "bottle",
        "bag" to "bag",
        "carton" to "carton",
        "ctn" to "carton",
        "dozen" to "dozen",
        "dz" to "dozen",
        "tin" to "tin",
        "roll" to "roll",
        "pair" to "pair",
        "sachet" to "sachet"
    )

    fun normalizeToUnitId(raw: String, customUnits: List<LocalizedUnitSpec> = emptyList()): String {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return "piece"
        val lower = cleaned.lowercase()
        aliasMap[lower]?.let { return it }
        (customUnits + defaultUnits).firstOrNull { spec ->
            spec.unitId.equals(cleaned, ignoreCase = true) ||
                spec.symbol.equals(cleaned, ignoreCase = true) ||
                spec.nameEn.equals(cleaned, ignoreCase = true) ||
                spec.nameAm.equals(cleaned, ignoreCase = true) ||
                spec.nameOm.equals(cleaned, ignoreCase = true)
        }?.let { return it.unitId }
        return cleaned
    }

    fun localize(
        unitOrId: String,
        language: AppLanguage,
        customUnits: List<LocalizedUnitSpec> = emptyList()
    ): String {
        val canonical = normalizeToUnitId(unitOrId, customUnits)
        val spec = customUnits.firstOrNull { it.unitId == canonical }
            ?: defaultUnits.firstOrNull { it.unitId == canonical }
        return spec?.localizedName(language) ?: unitOrId.ifBlank { canonical }
    }

    fun symbolFor(
        unitOrId: String,
        customUnits: List<LocalizedUnitSpec> = emptyList()
    ): String {
        val canonical = normalizeToUnitId(unitOrId, customUnits)
        val spec = customUnits.firstOrNull { it.unitId == canonical }
            ?: defaultUnits.firstOrNull { it.unitId == canonical }
        return spec?.symbol?.takeIf { it.isNotBlank() } ?: unitOrId.ifBlank { canonical }
    }

    fun isConvertibleBulkUnit(unitId: String): Boolean {
        val canonical = normalizeToUnitId(unitId)
        return canonical in setOf("package", "box", "carton", "dozen", "bag", "roll")
    }
}
