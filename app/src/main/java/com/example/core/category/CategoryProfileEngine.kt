package com.example.core.category

import com.example.core.i18n.AppLanguage
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.ceil

@Serializable
data class LocalizedLabel(
    val en: String,
    val am: String = en,
    val om: String = en
) {
    fun resolve(language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> en
        AppLanguage.AMHARIC -> am.ifBlank { en }
        AppLanguage.AFAAN_OROMO -> om.ifBlank { en }
    }
}

@Serializable
enum class CategoryFieldInputType {
    TEXT,
    NUMBER,
    BOOLEAN,
    SELECT
}

@Serializable
data class CategoryFieldSpec(
    val key: String,
    val label: LocalizedLabel,
    val placeholder: LocalizedLabel = LocalizedLabel(""),
    val inputType: CategoryFieldInputType = CategoryFieldInputType.TEXT,
    val required: Boolean = false,
    val showInCard: Boolean = true,
    val showInPos: Boolean = false,
    val options: List<String> = emptyList()
)

@Serializable
data class CategoryTerms(
    val itemsPlural: LocalizedLabel,
    val itemSingular: LocalizedLabel,
    val addItem: LocalizedLabel,
    val itemName: LocalizedLabel,
    val soldToday: LocalizedLabel,
    val activeItems: LocalizedLabel,
    val lowStockAlert: LocalizedLabel,
    val expiringAlert: LocalizedLabel,
    val expiredLabel: LocalizedLabel,
    val inventoryTitle: LocalizedLabel,
    val posTitle: LocalizedLabel,
    val emptyCatalogTitle: LocalizedLabel,
    val emptyCatalogSubtitle: LocalizedLabel,
    val expiryLabel: LocalizedLabel,
    val batchLabel: LocalizedLabel,
    val categoryGroupLabel: LocalizedLabel,
    val searchItemsHint: LocalizedLabel,
    val stockTabShort: LocalizedLabel,
    val posTabShort: LocalizedLabel
)

@Serializable
data class CategoryRules(
    val tracksExpiry: Boolean = false,
    val warnsBeforeExpiryDays: Int = 30,
    val blockExpiredSale: Boolean = false,
    val tracksBatchNumber: Boolean = false,
    val supportsFlexibleQuantity: Boolean = true,
    val supportsPortionLabel: Boolean = false,
    val defaultLowStockThreshold: Int = 5
)

@Serializable
data class BusinessCategoryProfile(
    val profileId: String,
    val displayName: LocalizedLabel,
    val aliases: List<String> = emptyList(),
    val preferredUnitIds: List<String> = listOf("piece", "package", "box"),
    val defaultSellingUnitId: String = "piece",
    val defaultPurchaseUnitId: String = "package",
    val terms: CategoryTerms,
    val rules: CategoryRules,
    val fields: List<CategoryFieldSpec> = emptyList(),
    val sampleHighlights: List<String> = emptyList()
)

enum class ExpiryStatus {
    NONE,
    OK,
    EXPIRING_SOON,
    EXPIRED
}

object CategoryProfileRegistry {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private const val MS_PER_DAY = 86_400_000L

    val pharmacyProfile = BusinessCategoryProfile(
        profileId = "pharmacy",
        displayName = LocalizedLabel("Pharmacy", "ፋርማሲ", "Faarmaasii"),
        aliases = listOf("pharmacy", "drugstore", "drug store", "chemist", "medicine", "clinic"),
        preferredUnitIds = listOf("box", "package", "bottle", "sachet", "piece", "milliliter", "gram"),
        defaultSellingUnitId = "piece",
        defaultPurchaseUnitId = "box",
        terms = CategoryTerms(
            itemsPlural = LocalizedLabel("Medicines", "መድሃኒቶች", "Qorichoota"),
            itemSingular = LocalizedLabel("Medicine", "መድሃኒት", "Qoricha"),
            addItem = LocalizedLabel("Add Medicine", "መድሃኒት ጨምር", "Qoricha Dabali"),
            itemName = LocalizedLabel("Medicine Name", "የመድሃኒት ስም", "Maqaa Qorichaa"),
            soldToday = LocalizedLabel("Medicines Sold Today", "ዛሬ የተሸጡ መድሃኒቶች", "Qoricha Har'a Gurgurame"),
            activeItems = LocalizedLabel("Active Medicines", "ያሉ መድሃኒቶች", "Qorichoota Jiran"),
            lowStockAlert = LocalizedLabel("Low Medicine Stock", "መድሃኒት እያለቀ ነው", "Qorichi Xiqqaate"),
            expiringAlert = LocalizedLabel("Expiring Soon", "ጊዜው ሊያልቅ ነው", "Yeroon Irra Darbuuf"),
            expiredLabel = LocalizedLabel("Expired", "ጊዜው ያለፈበት", "Yeroon Irra Darbe"),
            inventoryTitle = LocalizedLabel("Medicine Inventory", "የመድሃኒት ክምችት", "Kuusaa Qorichaa"),
            posTitle = LocalizedLabel("Dispense & POS", "መድሃኒት መሸጫ", "Gurgurtaa Qorichaa"),
            emptyCatalogTitle = LocalizedLabel("Your pharmacy shelf is empty", "የፋርማሲ መደርደሪያዎ ባዶ ነው", "Kuusaan faarmaasii duwwaa dha"),
            emptyCatalogSubtitle = LocalizedLabel(
                "Add medicines with dosage, strength, batch number, and expiry dates to start dispensing.",
                "መድሃኒቶችን ከዶዝ፣ ጥንካሬ፣ ባች ቁጥር እና የአገልግሎት ጊዜ ጋር ያክሉ።",
                "Qorichoota doozii, cimina, lakkoofsa baachii fi guyyaa dhumaa waliin dabali."
            ),
            expiryLabel = LocalizedLabel("Expiry Date", "የአገልግሎት ጊዜ", "Guyyaa Dhumaa"),
            batchLabel = LocalizedLabel("Batch Number", "ባች ቁጥር", "Lakkoofsa Baachii"),
            categoryGroupLabel = LocalizedLabel("Therapeutic Class", "የመድሃኒት ምድብ", "Gosa Qorichaa"),
            searchItemsHint = LocalizedLabel("Search medicines, batch, dosage...", "መድሃኒት፣ ባች ወይም ዶዝ ይፈልጉ...", "Qoricha, baachii, doozii barbaadi..."),
            stockTabShort = LocalizedLabel("Meds", "መድሃኒት", "Qoricha"),
            posTabShort = LocalizedLabel("Dispense", "መሸጫ", "Gurguri")
        ),
        rules = CategoryRules(
            tracksExpiry = true,
            warnsBeforeExpiryDays = 60,
            blockExpiredSale = true,
            tracksBatchNumber = true,
            supportsFlexibleQuantity = true,
            supportsPortionLabel = false,
            defaultLowStockThreshold = 10
        ),
        fields = listOf(
            CategoryFieldSpec(
                key = "dosage",
                label = LocalizedLabel("Dosage Form", "የመድሃኒት ዓይነት", "Bifa Qorichaa"),
                placeholder = LocalizedLabel("e.g. Tablet, Syrup, Capsule"),
                inputType = CategoryFieldInputType.SELECT,
                showInCard = true,
                showInPos = true,
                options = listOf("Tablet", "Capsule", "Syrup", "Injection", "Cream", "Drops", "Inhaler", "Powder")
            ),
            CategoryFieldSpec(
                key = "strength",
                label = LocalizedLabel("Strength", "ጥንካሬ", "Cimina"),
                placeholder = LocalizedLabel("e.g. 500mg, 250mg/5ml"),
                inputType = CategoryFieldInputType.TEXT,
                showInCard = true,
                showInPos = true
            ),
            CategoryFieldSpec(
                key = "activeIngredient",
                label = LocalizedLabel("Active Ingredient", "ዋና ንጥረ ነገር", "Qabiyyee Ijoo"),
                placeholder = LocalizedLabel("e.g. Amoxicillin"),
                inputType = CategoryFieldInputType.TEXT,
                showInCard = false,
                showInPos = false
            ),
            CategoryFieldSpec(
                key = "manufacturer",
                label = LocalizedLabel("Manufacturer", "አምራች", "Oomishtuu"),
                placeholder = LocalizedLabel("e.g. EPHARM"),
                inputType = CategoryFieldInputType.TEXT,
                showInCard = false,
                showInPos = false
            ),
            CategoryFieldSpec(
                key = "prescriptionRequired",
                label = LocalizedLabel("Prescription Required (Rx)", "የዶክተር ትዕዛዝ ያስፈልጋል (Rx)", "Ajaja Hakiimaa Barbaachisa (Rx)"),
                inputType = CategoryFieldInputType.BOOLEAN,
                showInCard = true,
                showInPos = true
            )
        ),
        sampleHighlights = listOf("Dosage & Strength", "Batch & Expiry", "Blocks Expired Sales")
    )

    val groceryProfile = BusinessCategoryProfile(
        profileId = "grocery",
        displayName = LocalizedLabel("Grocery", "ግሮሰሪ", "Giroosarii"),
        aliases = listOf("grocery", "supermarket", "mini market", "minimarket", "market", "food store", "spices"),
        preferredUnitIds = listOf("kilogram", "gram", "liter", "milliliter", "piece", "bag", "carton", "bottle", "tin"),
        defaultSellingUnitId = "kilogram",
        defaultPurchaseUnitId = "bag",
        terms = CategoryTerms(
            itemsPlural = LocalizedLabel("Grocery Items", "የግሮሰሪ እቃዎች", "Meeshaalee Giroosarii"),
            itemSingular = LocalizedLabel("Grocery Item", "የግሮሰሪ እቃ", "Meeshaa Giroosarii"),
            addItem = LocalizedLabel("Add Grocery Item", "የግሮሰሪ እቃ ጨምር", "Meeshaa Dabali"),
            itemName = LocalizedLabel("Grocery Item Name", "የእቃው ስም", "Maqaa Meeshaa"),
            soldToday = LocalizedLabel("Grocery Items Sold", "ዛሬ የተሸጡ እቃዎች", "Meeshaa Har'a Gurgurame"),
            activeItems = LocalizedLabel("Active Grocery Items", "ያሉ የግሮሰሪ እቃዎች", "Meeshaalee Jiran"),
            lowStockAlert = LocalizedLabel("Running Low", "ሊያልቅ የተቃረበ", "Xiqqaachaa Jira"),
            expiringAlert = LocalizedLabel("Freshness / Expiring", "ጊዜው ሊያልቅ ነው", "Yeroon Irra Darbuuf"),
            expiredLabel = LocalizedLabel("Expired", "ጊዜው ያለፈበት", "Yeroon Irra Darbe"),
            inventoryTitle = LocalizedLabel("Grocery Stock", "የግሮሰሪ ክምችት", "Kuusaa Giroosarii"),
            posTitle = LocalizedLabel("Grocery Checkout", "የግሮሰሪ ሽያጭ", "Gurgurtaa Giroosarii"),
            emptyCatalogTitle = LocalizedLabel("Your grocery shelves are empty", "የግሮሰሪ መደርደሪያዎ ባዶ ነው", "Kuusaan giroosarii duwwaa dha"),
            emptyCatalogSubtitle = LocalizedLabel(
                "Add items sold by kilogram, gram, liter, or piece with fresh expiry tracking.",
                "በኪሎ፣ ግራም፣ ሊትር ወይም ፒስ የሚሸጡ እቃዎችን ያክሉ።",
                "Meeshaalee kiiloo, giraamii, liitira ykn muraasaan gurguraman dabali."
            ),
            expiryLabel = LocalizedLabel("Best Before / Expiry", "የአገልግሎት ጊዜ", "Guyyaa Dhumaa"),
            batchLabel = LocalizedLabel("Lot / Batch", "ባች ቁጥር", "Lakkoofsa Baachii"),
            categoryGroupLabel = LocalizedLabel("Aisle / Section", "ክፍል / ምድብ", "Kutaa / Gosa"),
            searchItemsHint = LocalizedLabel("Search groceries, brand, origin...", "የግሮሰሪ እቃ ይፈልጉ...", "Meeshaa giroosarii barbaadi..."),
            stockTabShort = LocalizedLabel("Stock", "ክምችት", "Kuusaa"),
            posTabShort = LocalizedLabel("POS", "ሽያጭ", "Gurguri")
        ),
        rules = CategoryRules(
            tracksExpiry = true,
            warnsBeforeExpiryDays = 14,
            blockExpiredSale = false,
            tracksBatchNumber = false,
            supportsFlexibleQuantity = true,
            supportsPortionLabel = true,
            defaultLowStockThreshold = 8
        ),
        fields = listOf(
            CategoryFieldSpec(
                key = "brand",
                label = LocalizedLabel("Brand", "ብራንድ", "Biraandii"),
                placeholder = LocalizedLabel("e.g. Hayat, Fresh"),
                inputType = CategoryFieldInputType.TEXT,
                showInCard = true,
                showInPos = false
            ),
            CategoryFieldSpec(
                key = "origin",
                label = LocalizedLabel("Origin", "ምንጭ", "Madda"),
                placeholder = LocalizedLabel("e.g. Local Farm, Imported"),
                inputType = CategoryFieldInputType.TEXT,
                showInCard = false,
                showInPos = false
            ),
            CategoryFieldSpec(
                key = "storage",
                label = LocalizedLabel("Storage", "አቀማመጥ", "Kuusaa"),
                inputType = CategoryFieldInputType.SELECT,
                showInCard = true,
                showInPos = false,
                options = listOf("Dry Shelf", "Refrigerated", "Frozen", "Cool & Dark")
            )
        ),
        sampleHighlights = listOf("Kg / Gram / Liter", "Flexible Weights", "Expiry Reminders")
    )

    val electronicsProfile = BusinessCategoryProfile(
        profileId = "electronics",
        displayName = LocalizedLabel("Electronics", "ኤሌክትሮኒክስ", "Elektirooniksii"),
        aliases = listOf("electronics", "phone", "mobile", "computer", "tech", "appliance", "gadgets"),
        preferredUnitIds = listOf("piece", "box", "pair", "meter", "package", "roll"),
        defaultSellingUnitId = "piece",
        defaultPurchaseUnitId = "box",
        terms = CategoryTerms(
            itemsPlural = LocalizedLabel("Devices & Accessories", "መሳሪያዎች እና እቃዎች", "Meeshaalee Elektirooniksii"),
            itemSingular = LocalizedLabel("Device", "መሳሪያ", "Meeshaa"),
            addItem = LocalizedLabel("Add Device", "መሳሪያ ጨምር", "Meeshaa Dabali"),
            itemName = LocalizedLabel("Device / Model Name", "የመሳሪያ / ሞዴል ስም", "Maqaa Meeshaa / Moodela"),
            soldToday = LocalizedLabel("Devices Sold Today", "ዛሬ የተሸጡ መሳሪያዎች", "Meeshaa Har'a Gurgurame"),
            activeItems = LocalizedLabel("Active Devices", "ያሉ መሳሪያዎች", "Meeshaalee Jiran"),
            lowStockAlert = LocalizedLabel("Low Device Stock", "መሳሪያ እያለቀ ነው", "Meeshaan Xiqqaate"),
            expiringAlert = LocalizedLabel("Stock Alerts", "የክምችት ማስጠንቀቂያ", "Akeekkachiisa Kuusaa"),
            expiredLabel = LocalizedLabel("Outdated", "ጊዜው ያለፈበት", "Yeroon Irra Darbe"),
            inventoryTitle = LocalizedLabel("Device Inventory", "የኤሌክትሮኒክስ ክምችት", "Kuusaa Elektirooniksii"),
            posTitle = LocalizedLabel("Electronics POS", "የኤሌክትሮኒክስ ሽያጭ", "Gurgurtaa Elektirooniksii"),
            emptyCatalogTitle = LocalizedLabel("No devices registered yet", "ምንም መሳሪያ አልተመዘገበም", "Meeshaan hin galmoofne"),
            emptyCatalogSubtitle = LocalizedLabel(
                "Add phones, accessories, or appliances with brand, model, serial number, and warranty.",
                "ስልኮችና መሳሪያዎችን ከብራንድ፣ ሞዴል፣ ሴሪያል እና ዋስትና ጋር ያክሉ።",
                "Bilbiloota fi meeshaalee biraandii, moodela, seeriyaala fi waastinaa waliin dabali."
            ),
            expiryLabel = LocalizedLabel("Warranty End Date", "የዋስትና ማብቂያ", "Guyyaa Waastinaa"),
            batchLabel = LocalizedLabel("Serial / Batch No.", "ሴሪያል / ባች ቁጥር", "Lakkoofsa Seeriyaalaa"),
            categoryGroupLabel = LocalizedLabel("Device Category", "የመሳሪያ ምድብ", "Gosa Meeshaa"),
            searchItemsHint = LocalizedLabel("Search model, brand, serial...", "ሞዴል፣ ብራንድ ወይም ሴሪያል ይፈልጉ...", "Moodela, biraandii, seeriyaala barbaadi..."),
            stockTabShort = LocalizedLabel("Devices", "መሳሪያ", "Meeshaa"),
            posTabShort = LocalizedLabel("Sell", "ሽያጭ", "Gurguri")
        ),
        rules = CategoryRules(
            tracksExpiry = false,
            warnsBeforeExpiryDays = 30,
            blockExpiredSale = false,
            tracksBatchNumber = true,
            supportsFlexibleQuantity = false,
            supportsPortionLabel = false,
            defaultLowStockThreshold = 3
        ),
        fields = listOf(
            CategoryFieldSpec(
                key = "brand",
                label = LocalizedLabel("Brand", "ብራንድ", "Biraandii"),
                placeholder = LocalizedLabel("e.g. Samsung, Apple, Tecno"),
                inputType = CategoryFieldInputType.TEXT,
                showInCard = true,
                showInPos = true
            ),
            CategoryFieldSpec(
                key = "model",
                label = LocalizedLabel("Model", "ሞዴል", "Moodela"),
                placeholder = LocalizedLabel("e.g. Galaxy A55"),
                inputType = CategoryFieldInputType.TEXT,
                showInCard = true,
                showInPos = true
            ),
            CategoryFieldSpec(
                key = "warrantyMonths",
                label = LocalizedLabel("Warranty (Months)", "ዋስትና (ወራት)", "Waastinaa (Ji'oota)"),
                placeholder = LocalizedLabel("e.g. 12"),
                inputType = CategoryFieldInputType.NUMBER,
                showInCard = true,
                showInPos = true
            ),
            CategoryFieldSpec(
                key = "condition",
                label = LocalizedLabel("Condition", "ሁኔታ", "Haala"),
                inputType = CategoryFieldInputType.SELECT,
                showInCard = false,
                showInPos = false,
                options = listOf("Brand New", "Open Box", "Refurbished", "Used")
            )
        ),
        sampleHighlights = listOf("Brand & Model", "Serial / IMEI Tracking", "Warranty Months")
    )

    val clothingProfile = BusinessCategoryProfile(
        profileId = "clothing",
        displayName = LocalizedLabel("Clothing", "ልብስ", "Uffata"),
        aliases = listOf("clothing", "fashion", "boutique", "apparel", "garment", "shoes", "wear"),
        preferredUnitIds = listOf("piece", "pair", "dozen", "package", "meter"),
        defaultSellingUnitId = "piece",
        defaultPurchaseUnitId = "dozen",
        terms = CategoryTerms(
            itemsPlural = LocalizedLabel("Apparel & Items", "ልብሶች እና እቃዎች", "Uffataalee"),
            itemSingular = LocalizedLabel("Item", "ልብስ", "Uffata"),
            addItem = LocalizedLabel("Add Apparel Item", "ልብስ ጨምር", "Uffata Dabali"),
            itemName = LocalizedLabel("Style / Item Name", "የልብስ ስም", "Maqaa Uffataa"),
            soldToday = LocalizedLabel("Pieces Sold Today", "ዛሬ የተሸጡ ልብሶች", "Uffata Har'a Gurgurame"),
            activeItems = LocalizedLabel("Active Styles", "ያሉ ዓይነቶች", "Uffataalee Jiran"),
            lowStockAlert = LocalizedLabel("Low Size / Stock", "ልብስ እያለቀ ነው", "Uffanni Xiqqaate"),
            expiringAlert = LocalizedLabel("Stock Alerts", "የክምችት ማስጠንቀቂያ", "Akeekkachiisa Kuusaa"),
            expiredLabel = LocalizedLabel("Cleared", "ተጠናቋል", "Xumurame"),
            inventoryTitle = LocalizedLabel("Apparel Inventory", "የልብስ ክምችት", "Kuusaa Uffataa"),
            posTitle = LocalizedLabel("Boutique POS", "የልብስ ሽያጭ", "Gurgurtaa Uffataa"),
            emptyCatalogTitle = LocalizedLabel("Your clothing rack is empty", "የልብስ መደርደሪያዎ ባዶ ነው", "Kuusaan uffataa duwwaa dha"),
            emptyCatalogSubtitle = LocalizedLabel(
                "Add garments and footwear with size, color, material, and style details.",
                "ልብሶችንና ጫማዎችን ከመጠን፣ ቀለም እና ጨርቅ ዓይነት ጋር ያክሉ።",
                "Uffataalee fi kophee safara, halluu fi gosa waliin dabali."
            ),
            expiryLabel = LocalizedLabel("Season End", "የወቅቱ ማብቂያ", "Dhuma Waqtii"),
            batchLabel = LocalizedLabel("Style / Lot Code", "የስታይል ኮድ", "Koodii Isitaayilii"),
            categoryGroupLabel = LocalizedLabel("Collection", "ምድብ / ስብስብ", "Gosa Uffataa"),
            searchItemsHint = LocalizedLabel("Search style, size, color...", "ስታይል፣ መጠን ወይም ቀለም ይፈልጉ...", "Isitaayilii, safara, halluu barbaadi..."),
            stockTabShort = LocalizedLabel("Apparel", "ልብስ", "Uffata"),
            posTabShort = LocalizedLabel("Sell", "ሽያጭ", "Gurguri")
        ),
        rules = CategoryRules(
            tracksExpiry = false,
            warnsBeforeExpiryDays = 30,
            blockExpiredSale = false,
            tracksBatchNumber = false,
            supportsFlexibleQuantity = false,
            supportsPortionLabel = false,
            defaultLowStockThreshold = 4
        ),
        fields = listOf(
            CategoryFieldSpec(
                key = "size",
                label = LocalizedLabel("Size", "መጠን", "Safara"),
                placeholder = LocalizedLabel("e.g. S, M, L, XL, 42"),
                inputType = CategoryFieldInputType.TEXT,
                showInCard = true,
                showInPos = true
            ),
            CategoryFieldSpec(
                key = "color",
                label = LocalizedLabel("Color", "ቀለም", "Halluu"),
                placeholder = LocalizedLabel("e.g. Black, Navy, White"),
                inputType = CategoryFieldInputType.TEXT,
                showInCard = true,
                showInPos = true
            ),
            CategoryFieldSpec(
                key = "material",
                label = LocalizedLabel("Material", "ጨርቅ", "Meesshaa"),
                placeholder = LocalizedLabel("e.g. Cotton, Denim, Silk"),
                inputType = CategoryFieldInputType.TEXT,
                showInCard = false,
                showInPos = false
            ),
            CategoryFieldSpec(
                key = "gender",
                label = LocalizedLabel("Audience", "ለማን", "Koorniyaa"),
                inputType = CategoryFieldInputType.SELECT,
                showInCard = false,
                showInPos = false,
                options = listOf("Unisex", "Women", "Men", "Kids")
            )
        ),
        sampleHighlights = listOf("Size & Color", "Material Details", "Piece / Pair / Dozen")
    )

    val restaurantProfile = BusinessCategoryProfile(
        profileId = "restaurant",
        displayName = LocalizedLabel("Restaurant", "ምግብ ቤት", "Mana Nyaataa"),
        aliases = listOf("restaurant", "cafe", "bakery", "coffee", "food", "kitchen", "eatery", "fast food"),
        preferredUnitIds = listOf("piece", "liter", "milliliter", "gram", "kilogram", "bottle", "package"),
        defaultSellingUnitId = "piece",
        defaultPurchaseUnitId = "kilogram",
        terms = CategoryTerms(
            itemsPlural = LocalizedLabel("Menu Items", "የምግብ ዝርዝር", "Nyaataalee"),
            itemSingular = LocalizedLabel("Dish", "ምግብ", "Nyaata"),
            addItem = LocalizedLabel("Add Menu Item", "ምግብ ጨምር", "Nyaata Dabali"),
            itemName = LocalizedLabel("Dish / Drink Name", "የምግብ / መጠጥ ስም", "Maqaa Nyaataa / Dhugaatii"),
            soldToday = LocalizedLabel("Orders Sold Today", "ዛሬ የተሸጡ ምግቦች", "Ajaja Har'a Gurgurame"),
            activeItems = LocalizedLabel("Active Menu Items", "ያሉ ምግቦች", "Nyaataalee Jiran"),
            lowStockAlert = LocalizedLabel("Low Prep Stock", "ክምችት እያለቀ ነው", "Qophiin Xiqqaate"),
            expiringAlert = LocalizedLabel("Freshness Alerts", "የትኩስነት ማስጠንቀቂያ", "Akeekkachiisa Qulqullinaa"),
            expiredLabel = LocalizedLabel("Expired", "ጊዜው ያለፈበት", "Yeroon Irra Darbe"),
            inventoryTitle = LocalizedLabel("Menu & Kitchen Stock", "የምግብ ዝርዝር", "Meenuu fi Kuusaa"),
            posTitle = LocalizedLabel("Order Counter", "የትዕዛዝ ሽያጭ", "Gurgurtaa Ajajaa"),
            emptyCatalogTitle = LocalizedLabel("Your menu is empty", "የምግብ ዝርዝርዎ ባዶ ነው", "Meenuun keessan duwwaa dha"),
            emptyCatalogSubtitle = LocalizedLabel(
                "Add dishes and drinks with serving sizes, prep time, and dietary tags.",
                "ምግቦችና መጠጦችን ከአገልግሎት መጠን እና የማዘጋጃ ጊዜ ጋር ያክሉ።",
                "Nyaataalee fi dhugaatii safara dhiyeessii fi yeroo qophii waliin dabali."
            ),
            expiryLabel = LocalizedLabel("Use By Date", "የሚጠቀሙበት ቀን", "Guyyaa Itti Fayyadamaa"),
            batchLabel = LocalizedLabel("Prep Batch", "የዝግጅት ባች", "Baachii Qophii"),
            categoryGroupLabel = LocalizedLabel("Menu Section", "የመኑ ክፍል", "Kutaa Meenuu"),
            searchItemsHint = LocalizedLabel("Search dishes, drinks, dietary...", "ምግብ ወይም መጠጥ ይፈልጉ...", "Nyaata ykn dhugaatii barbaadi..."),
            stockTabShort = LocalizedLabel("Menu", "መኑ", "Meenuu"),
            posTabShort = LocalizedLabel("Orders", "ትዕዛዝ", "Ajaja")
        ),
        rules = CategoryRules(
            tracksExpiry = true,
            warnsBeforeExpiryDays = 3,
            blockExpiredSale = false,
            tracksBatchNumber = false,
            supportsFlexibleQuantity = true,
            supportsPortionLabel = true,
            defaultLowStockThreshold = 6
        ),
        fields = listOf(
            CategoryFieldSpec(
                key = "servingSize",
                label = LocalizedLabel("Serving Size", "የአገልግሎት መጠን", "Safara Dhiyeessii"),
                placeholder = LocalizedLabel("e.g. Full Plate, Half, 500ml"),
                inputType = CategoryFieldInputType.TEXT,
                showInCard = true,
                showInPos = true
            ),
            CategoryFieldSpec(
                key = "prepMinutes",
                label = LocalizedLabel("Prep Time (Min)", "የማዘጋጃ ጊዜ (ደቂቃ)", "Yeroo Qophii (Daq.)"),
                placeholder = LocalizedLabel("e.g. 15"),
                inputType = CategoryFieldInputType.NUMBER,
                showInCard = true,
                showInPos = false
            ),
            CategoryFieldSpec(
                key = "dietary",
                label = LocalizedLabel("Dietary Tag", "የምግብ ዓይነት", "Gosa Nyaataa"),
                inputType = CategoryFieldInputType.SELECT,
                showInCard = true,
                showInPos = true,
                options = listOf("Regular", "Fasting / Vegan", "Vegetarian", "Halal", "Spicy", "Beverage")
            )
        ),
        sampleHighlights = listOf("Menu & Portions", "Prep Time & Dietary", "Freshness Tracking")
    )

    val cosmeticsProfile = BusinessCategoryProfile(
        profileId = "cosmetics",
        displayName = LocalizedLabel("Cosmetics", "ኮስሞቲክስ", "Miidhaginaa"),
        aliases = listOf("cosmetics", "beauty", "salon", "perfume", "skincare", "makeup"),
        preferredUnitIds = listOf("bottle", "piece", "milliliter", "gram", "box", "package", "sachet"),
        defaultSellingUnitId = "piece",
        defaultPurchaseUnitId = "box",
        terms = CategoryTerms(
            itemsPlural = LocalizedLabel("Beauty Products", "የውበት እቃዎች", "Meeshaalee Miidhaginaa"),
            itemSingular = LocalizedLabel("Product", "እቃ", "Meeshaa"),
            addItem = LocalizedLabel("Add Beauty Item", "የውበት እቃ ጨምር", "Meeshaa Dabali"),
            itemName = LocalizedLabel("Product Name", "የእቃው ስም", "Maqaa Meeshaa"),
            soldToday = LocalizedLabel("Items Sold Today", "ዛሬ የተሸጡ እቃዎች", "Meeshaa Har'a Gurgurame"),
            activeItems = LocalizedLabel("Active Products", "ያሉ እቃዎች", "Meeshaalee Jiran"),
            lowStockAlert = LocalizedLabel("Low Beauty Stock", "እቃ እያለቀ ነው", "Meeshaan Xiqqaate"),
            expiringAlert = LocalizedLabel("Expiring Soon", "ጊዜው ሊያልቅ ነው", "Yeroon Irra Darbuuf"),
            expiredLabel = LocalizedLabel("Expired", "ጊዜው ያለፈበት", "Yeroon Irra Darbe"),
            inventoryTitle = LocalizedLabel("Cosmetics Stock", "የኮስሞቲክስ ክምችት", "Kuusaa Miidhaginaa"),
            posTitle = LocalizedLabel("Beauty Counter POS", "የኮስሞቲክስ ሽያጭ", "Gurgurtaa Miidhaginaa"),
            emptyCatalogTitle = LocalizedLabel("No beauty products yet", "የውበት እቃ አልተመዘገበም", "Meeshaan miidhaginaa hin jiru"),
            emptyCatalogSubtitle = LocalizedLabel(
                "Track shades, skin types, volumes, batch numbers, and expiry dates.",
                "የቆዳ ዓይነት፣ መጠን፣ ባች ቁጥር እና የአገልግሎት ጊዜን ያስተዳድሩ።",
                "Halluu, gosa gogaa, baachii fi guyyaa dhumaa hordofi."
            ),
            expiryLabel = LocalizedLabel("Expiry / PAO Date", "የአገልግሎት ጊዜ", "Guyyaa Dhumaa"),
            batchLabel = LocalizedLabel("Batch Number", "ባች ቁጥር", "Lakkoofsa Baachii"),
            categoryGroupLabel = LocalizedLabel("Beauty Category", "ምድብ", "Gosa"),
            searchItemsHint = LocalizedLabel("Search brand, shade, skin type...", "ብራንድ፣ ቀለም ወይም ዓይነት ይፈልጉ...", "Biraandii, halluu barbaadi..."),
            stockTabShort = LocalizedLabel("Stock", "ክምችት", "Kuusaa"),
            posTabShort = LocalizedLabel("POS", "ሽያጭ", "Gurguri")
        ),
        rules = CategoryRules(
            tracksExpiry = true,
            warnsBeforeExpiryDays = 45,
            blockExpiredSale = false,
            tracksBatchNumber = true,
            supportsFlexibleQuantity = false,
            supportsPortionLabel = false,
            defaultLowStockThreshold = 5
        ),
        fields = listOf(
            CategoryFieldSpec(
                key = "brand",
                label = LocalizedLabel("Brand", "ብራንድ", "Biraandii"),
                placeholder = LocalizedLabel("e.g. Nivea, Dove"),
                inputType = CategoryFieldInputType.TEXT,
                showInCard = true,
                showInPos = false
            ),
            CategoryFieldSpec(
                key = "shade",
                label = LocalizedLabel("Shade / Scent", "ቀለም / ሽታ", "Halluu / Urgaa"),
                placeholder = LocalizedLabel("e.g. Rose, Warm Beige"),
                inputType = CategoryFieldInputType.TEXT,
                showInCard = true,
                showInPos = true
            ),
            CategoryFieldSpec(
                key = "skinType",
                label = LocalizedLabel("Skin / Hair Type", "የቆዳ / ፀጉር ዓይነት", "Gosa Gogaa / Rifeensaa"),
                inputType = CategoryFieldInputType.SELECT,
                showInCard = false,
                showInPos = false,
                options = listOf("All Types", "Dry", "Oily", "Combination", "Sensitive")
            )
        ),
        sampleHighlights = listOf("Shade & Skin Type", "Batch & Expiry", "Bottle / ml Units")
    )

    val hardwareProfile = BusinessCategoryProfile(
        profileId = "hardware",
        displayName = LocalizedLabel("Hardware", "ሃርድዌር", "Haardiweerii"),
        aliases = listOf("hardware", "construction", "tools", "building", "paint", "plumbing", "electrical"),
        preferredUnitIds = listOf("piece", "meter", "kilogram", "box", "roll", "bag", "tin", "liter", "pair"),
        defaultSellingUnitId = "piece",
        defaultPurchaseUnitId = "box",
        terms = CategoryTerms(
            itemsPlural = LocalizedLabel("Materials & Tools", "ዕቃዎች እና መሳሪያዎች", "Meeshaalee Ijaarsaa"),
            itemSingular = LocalizedLabel("Material", "ዕቃ", "Meeshaa"),
            addItem = LocalizedLabel("Add Material", "ዕቃ ጨምር", "Meeshaa Dabali"),
            itemName = LocalizedLabel("Material / Tool Name", "የዕቃ / መሳሪያ ስም", "Maqaa Meeshaa"),
            soldToday = LocalizedLabel("Materials Sold Today", "ዛሬ የተሸጡ ዕቃዎች", "Meeshaa Har'a Gurgurame"),
            activeItems = LocalizedLabel("Active Materials", "ያሉ ዕቃዎች", "Meeshaalee Jiran"),
            lowStockAlert = LocalizedLabel("Low Material Stock", "ዕቃ እያለቀ ነው", "Meeshaan Xiqqaate"),
            expiringAlert = LocalizedLabel("Stock Alerts", "የክምችት ማስጠንቀቂያ", "Akeekkachiisa Kuusaa"),
            expiredLabel = LocalizedLabel("Expired", "ጊዜው ያለፈበት", "Yeroon Irra Darbe"),
            inventoryTitle = LocalizedLabel("Hardware Stock", "የሃርድዌር ክምችት", "Kuusaa Haardiweerii"),
            posTitle = LocalizedLabel("Hardware Counter", "የሃርድዌር ሽያጭ", "Gurgurtaa Haardiweerii"),
            emptyCatalogTitle = LocalizedLabel("No materials in stock", "ምንም ዕቃ አልተመዘገበም", "Meeshaan kuusaa hin jiru"),
            emptyCatalogSubtitle = LocalizedLabel(
                "Add tools, cables, paint, and supplies with dimensions, grade, and bulk units.",
                "መሳሪያዎችን ከመጠን፣ ደረጃ እና ጅምላ መለኪያ ጋር ያክሉ።",
                "Meeshaalee safara fi sadarkaa isaanii waliin dabali."
            ),
            expiryLabel = LocalizedLabel("Shelf Life", "የአገልግሎት ጊዜ", "Yeroo Tajaajilaa"),
            batchLabel = LocalizedLabel("Lot / Heat No.", "ባች ቁጥር", "Lakkoofsa Baachii"),
            categoryGroupLabel = LocalizedLabel("Department", "ክፍል / ምድብ", "Kutaa"),
            searchItemsHint = LocalizedLabel("Search tools, size, brand...", "መሳሪያ፣ መጠን ወይም ብራንድ ይፈልጉ...", "Meeshaa, safara barbaadi..."),
            stockTabShort = LocalizedLabel("Stock", "ክምችት", "Kuusaa"),
            posTabShort = LocalizedLabel("POS", "ሽያጭ", "Gurguri")
        ),
        rules = CategoryRules(
            tracksExpiry = false,
            warnsBeforeExpiryDays = 30,
            blockExpiredSale = false,
            tracksBatchNumber = false,
            supportsFlexibleQuantity = true,
            supportsPortionLabel = false,
            defaultLowStockThreshold = 10
        ),
        fields = listOf(
            CategoryFieldSpec(
                key = "dimensions",
                label = LocalizedLabel("Size / Dimensions", "መጠን / ስፋት", "Safara"),
                placeholder = LocalizedLabel("e.g. 2 inch, 4mm x 50m"),
                inputType = CategoryFieldInputType.TEXT,
                showInCard = true,
                showInPos = true
            ),
            CategoryFieldSpec(
                key = "grade",
                label = LocalizedLabel("Grade / Spec", "ደረጃ", "Sadarkaa"),
                placeholder = LocalizedLabel("e.g. Heavy Duty, Grade 304"),
                inputType = CategoryFieldInputType.TEXT,
                showInCard = false,
                showInPos = false
            ),
            CategoryFieldSpec(
                key = "brand",
                label = LocalizedLabel("Brand", "ብራንድ", "Biraandii"),
                placeholder = LocalizedLabel("e.g. Bosch, Makita"),
                inputType = CategoryFieldInputType.TEXT,
                showInCard = true,
                showInPos = false
            )
        ),
        sampleHighlights = listOf("Meter / Kg / Roll", "Size & Grade", "Bulk Unit Conversion")
    )

    val generalStoreProfile = BusinessCategoryProfile(
        profileId = "general_store",
        displayName = LocalizedLabel("General Store", "ጠቅላላ ሱቅ", "Suuqii Waliigalaa"),
        aliases = listOf("general store", "general", "retail", "shop", "mini shop", "other", "kiosk"),
        preferredUnitIds = listOf("piece", "kilogram", "gram", "liter", "package", "box", "bottle", "carton", "dozen"),
        defaultSellingUnitId = "piece",
        defaultPurchaseUnitId = "package",
        terms = CategoryTerms(
            itemsPlural = LocalizedLabel("Products", "እቃዎች", "Meeshaalee"),
            itemSingular = LocalizedLabel("Product", "እቃ", "Meeshaa"),
            addItem = LocalizedLabel("Add Product", "እቃ ጨምር", "Meeshaa Dabali"),
            itemName = LocalizedLabel("Product Name", "የእቃው ስም", "Maqaa Meeshaa"),
            soldToday = LocalizedLabel("Items Sold Today", "ዛሬ የተሸጡ እቃዎች", "Meeshaa Har'a Gurgurame"),
            activeItems = LocalizedLabel("Active Items", "ያሉ እቃዎች", "Meeshaalee Jiran"),
            lowStockAlert = LocalizedLabel("Low Stock", "እቃ እያለቀ ነው", "Meeshaan Xiqqaate"),
            expiringAlert = LocalizedLabel("Expiring Soon", "ጊዜው ሊያልቅ ነው", "Yeroon Irra Darbuuf"),
            expiredLabel = LocalizedLabel("Expired", "ጊዜው ያለፈበት", "Yeroon Irra Darbe"),
            inventoryTitle = LocalizedLabel("Inventory", "ክምችት", "Kuusaa"),
            posTitle = LocalizedLabel("Point of Sale", "ሽያጭ", "Gurgurtaa"),
            emptyCatalogTitle = LocalizedLabel("Your inventory is empty", "ክምችትዎ ባዶ ነው", "Kuusaan keessan duwwaa dha"),
            emptyCatalogSubtitle = LocalizedLabel(
                "Add your first products or load sample items to start selling right away.",
                "ሽያጭ ለመጀመር የመጀመሪያ እቃዎችዎን ያክሉ።",
                "Gurgurtaa jalqabuuf meeshaalee jalqabaa dabali."
            ),
            expiryLabel = LocalizedLabel("Expiry Date", "የአገልግሎት ጊዜ", "Guyyaa Dhumaa"),
            batchLabel = LocalizedLabel("Batch Number", "ባች ቁጥር", "Lakkoofsa Baachii"),
            categoryGroupLabel = LocalizedLabel("Category", "ምድብ", "Gosa"),
            searchItemsHint = LocalizedLabel("Search products, SKU, barcode...", "እቃ፣ ኮድ ወይም ባርኮድ ይፈልጉ...", "Meeshaa, koodii barbaadi..."),
            stockTabShort = LocalizedLabel("Stock", "ክምችት", "Kuusaa"),
            posTabShort = LocalizedLabel("POS", "ሽያጭ", "Gurguri")
        ),
        rules = CategoryRules(
            tracksExpiry = true,
            warnsBeforeExpiryDays = 30,
            blockExpiredSale = false,
            tracksBatchNumber = false,
            supportsFlexibleQuantity = true,
            supportsPortionLabel = true,
            defaultLowStockThreshold = 5
        ),
        fields = listOf(
            CategoryFieldSpec(
                key = "brand",
                label = LocalizedLabel("Brand", "ብራንድ", "Biraandii"),
                placeholder = LocalizedLabel("Optional brand name"),
                inputType = CategoryFieldInputType.TEXT,
                showInCard = false,
                showInPos = false
            )
        ),
        sampleHighlights = listOf("Flexible Retail Units", "Barcode & Stock Alerts", "Optional Expiry Dates")
    )

    val defaultProfiles: List<BusinessCategoryProfile> = listOf(
        groceryProfile,
        electronicsProfile,
        clothingProfile,
        pharmacyProfile,
        cosmeticsProfile,
        restaurantProfile,
        hardwareProfile,
        generalStoreProfile
    )

    fun defaultProfile(): BusinessCategoryProfile = generalStoreProfile

    fun resolve(
        shopType: String,
        customOverrides: Map<String, BusinessCategoryProfile> = emptyMap()
    ): BusinessCategoryProfile {
        val cleaned = shopType.trim()
        if (cleaned.isEmpty()) {
            return customOverrides[generalStoreProfile.profileId] ?: generalStoreProfile
        }
        val lower = cleaned.lowercase()
        val allProfiles = buildList {
            addAll(customOverrides.values)
            defaultProfiles.forEach { base ->
                if (customOverrides.keys.none { it.equals(base.profileId, ignoreCase = true) }) {
                    add(base)
                }
            }
        }

        // 1. Exact ID or English display name match
        allProfiles.firstOrNull {
            it.profileId.equals(lower, ignoreCase = true) ||
                it.displayName.en.equals(cleaned, ignoreCase = true)
        }?.let { return it }

        // 2. Exact alias match
        allProfiles.firstOrNull { profile ->
            profile.aliases.any { it.equals(lower, ignoreCase = true) }
        }?.let { return it }

        // 3. Partial keyword match for custom shop type strings (e.g. "City Pharmacy", "Fresh Grocery")
        allProfiles.firstOrNull { profile ->
            profile.profileId != generalStoreProfile.profileId &&
                (lower.contains(profile.profileId) || profile.aliases.any { alias -> lower.contains(alias) })
        }?.let { return it }

        return customOverrides[generalStoreProfile.profileId] ?: generalStoreProfile
    }

    fun sortUnitIdsForProfile(
        availableUnitIds: List<String>,
        profile: BusinessCategoryProfile
    ): List<String> {
        val preferredOrder = profile.preferredUnitIds.withIndex().associate { it.value.lowercase() to it.index }
        return availableUnitIds.sortedWith(
            compareBy<String> { unitId ->
                preferredOrder[unitId.lowercase()] ?: Int.MAX_VALUE
            }
        )
    }

    fun parseAttributes(rawJson: String): Map<String, String> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty() || trimmed == "{}") return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, String>>(trimmed)
        }.getOrDefault(emptyMap())
    }

    fun encodeAttributes(attributes: Map<String, String>): String {
        val cleaned = attributes
            .mapKeys { it.key.trim() }
            .mapValues { it.value.trim() }
            .filter { it.key.isNotEmpty() && it.value.isNotEmpty() }
        if (cleaned.isEmpty()) return ""
        return runCatching {
            json.encodeToString(cleaned)
        }.getOrDefault("")
    }

    fun daysUntilExpiry(expiryDateMs: Long?, nowMs: Long = System.currentTimeMillis()): Int? {
        if (expiryDateMs == null || expiryDateMs <= 0L) return null
        val diff = expiryDateMs - nowMs
        return if (diff < 0L) {
            (diff / MS_PER_DAY).toInt()
        } else {
            ceil(diff.toDouble() / MS_PER_DAY.toDouble()).toInt()
        }
    }

    fun expiryStatus(
        expiryDateMs: Long?,
        nowMs: Long = System.currentTimeMillis(),
        warnBeforeDays: Int = 30
    ): ExpiryStatus {
        if (expiryDateMs == null || expiryDateMs <= 0L) return ExpiryStatus.NONE
        if (expiryDateMs < nowMs) return ExpiryStatus.EXPIRED
        val warnWindowMs = warnBeforeDays.coerceAtLeast(1).toLong() * MS_PER_DAY
        return if (expiryDateMs <= nowMs + warnWindowMs) {
            ExpiryStatus.EXPIRING_SOON
        } else {
            ExpiryStatus.OK
        }
    }

    fun formatAttributeValue(spec: CategoryFieldSpec, rawValue: String): String {
        val value = rawValue.trim()
        if (value.isEmpty()) return ""
        return when (spec.inputType) {
            CategoryFieldInputType.BOOLEAN -> if (value.equals("true", ignoreCase = true) || value == "1") {
                if (spec.key == "prescriptionRequired") "Rx" else spec.label.en
            } else {
                ""
            }
            else -> value
        }
    }

    fun profilePreviewLine(profile: BusinessCategoryProfile, language: AppLanguage): String {
        val highlights = profile.sampleHighlights.take(3).joinToString(" • ")
        return "${profile.terms.itemsPlural.resolve(language)} • $highlights"
    }

    fun toJson(profile: BusinessCategoryProfile): String = json.encodeToString(profile)

    fun fromJson(rawJson: String): BusinessCategoryProfile? {
        if (rawJson.isBlank()) return null
        return runCatching {
            json.decodeFromString<BusinessCategoryProfile>(rawJson)
        }.getOrNull()
    }
}
