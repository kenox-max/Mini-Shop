package com.example.core.category

import com.example.core.i18n.AppLanguage
import kotlinx.serialization.Serializable

@Serializable
enum class ModuleGroup {
    UNIVERSAL_CORE,
    CATEGORY_SPECIFIC,
    OPTIONAL
}

@Serializable
enum class BusinessModuleId(val key: String) {
    // Universal core modules
    DASHBOARD("dashboard"),
    POS("pos"),
    INVENTORY("inventory"),
    PURCHASING("purchasing"),
    SUPPLIERS("suppliers"),
    CUSTOMERS("customers"),
    EXPENSES("expenses"),
    REPORTS("reports"),
    STAFF_ROLES("staff_roles"),
    SETTINGS_BACKUP("settings_backup"),
    SUPPORT("support"),

    // Category-specific & optional industry modules
    BATCH_FEFO("batch_fefo"),
    PHARMACY_RX("pharmacy_rx"),
    PRODUCT_VARIANTS("product_variants"),
    SERIAL_WARRANTY("serial_warranty"),
    REPAIR_SERVICE("repair_service"),
    RESTAURANT_TABLES_ORDERS("restaurant_tables_orders"),
    RECIPES_WASTE("recipes_waste"),
    CASHIER_SHIFTS("cashier_shifts"),
    PROMOTIONS("promotions"),
    PROJECT_SALES("project_sales"),
    BOOKSHOP_BUNDLES("bookshop_bundles");

    companion object {
        fun fromKey(raw: String): BusinessModuleId? =
            entries.firstOrNull { it.key.equals(raw.trim(), ignoreCase = true) || it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

@Serializable
enum class DashboardWidgetId {
    TODAY_SALES_HERO,
    TODAY_PROFIT_KPI,
    ACTIVE_ITEMS_KPI,
    LOW_STOCK_KPI,
    RECEIVABLES_KPI,
    EXPIRY_ALERT_BANNER,
    PHARMACY_OPERATIONS_CARD,
    ELECTRONICS_OPERATIONS_CARD,
    VARIANTS_OVERVIEW_CARD,
    RESTAURANT_OPERATIONS_CARD,
    SHIFTS_PROMOS_CARD,
    HARDWARE_PROJECTS_CARD,
    BOOKSHOP_CATALOG_CARD,
    OTHER_PROFILE_CARD
}

@Serializable
data class BusinessModuleSpec(
    val id: BusinessModuleId,
    val group: ModuleGroup,
    val title: LocalizedLabel,
    val description: LocalizedLabel,
    val ownerOnly: Boolean = false
)

object BusinessModuleRegistry {
    val allModules: List<BusinessModuleSpec> = listOf(
        BusinessModuleSpec(
            id = BusinessModuleId.DASHBOARD,
            group = ModuleGroup.UNIVERSAL_CORE,
            title = LocalizedLabel("Dashboard", "ዳሽቦርድ", "Daashboordii"),
            description = LocalizedLabel(
                "Business overview and live KPIs.",
                "የንግድ አጠቃላይ እይታ እና ቁልፍ መለኪያዎች።",
                "Ilaalcha waliigalaa fi lakkoofsota ijoo daldalaa."
            )
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.POS,
            group = ModuleGroup.UNIVERSAL_CORE,
            title = LocalizedLabel("Sales & POS", "ሽያጭ እና POS", "Gurgurtaa fi POS"),
            description = LocalizedLabel(
                "Checkout, barcode sales, receipts, and refunds.",
                "ፈጣን ሽያጭ፣ ባርኮድ፣ ደረሰኝ እና ተመላሽ።",
                "Gurgurtaa saffisaa, baarkoodii, nagahee fi deebii."
            )
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.INVENTORY,
            group = ModuleGroup.UNIVERSAL_CORE,
            title = LocalizedLabel("Inventory", "ክምችት", "Kuusaa"),
            description = LocalizedLabel(
                "Catalog, units, conversions, and stock alerts.",
                "የእቃ ዝርዝር፣ መለኪያ እና የክምችት ማስጠንቀቂያ።",
                "Tarree meeshaa, safartuu fi akeekkachiisa kuusaa."
            )
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.PURCHASING,
            group = ModuleGroup.UNIVERSAL_CORE,
            title = LocalizedLabel("Purchasing", "ግዥዎች", "Bittaa"),
            description = LocalizedLabel(
                "Purchase orders and stock receiving.",
                "የግዥ ትዕዛዝ እና እቃ መቀበል።",
                "Ajaja bittaa fi meeshaa fudhachuu."
            ),
            ownerOnly = true
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.SUPPLIERS,
            group = ModuleGroup.UNIVERSAL_CORE,
            title = LocalizedLabel("Suppliers", "አቅራቢዎች", "Dhiyeessitoota"),
            description = LocalizedLabel(
                "Vendor directory and payables tracking.",
                "የአቅራቢዎች ዝርዝር እና እዳ መከታተያ።",
                "Tarree dhiyeessitootaa fi liqii kaffalamu."
            ),
            ownerOnly = true
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.CUSTOMERS,
            group = ModuleGroup.UNIVERSAL_CORE,
            title = LocalizedLabel("Customers & Credit", "ደንበኞች እና ብድር", "Maamiltootaa fi Liqii"),
            description = LocalizedLabel(
                "Customer profiles, credit sales, and statements.",
                "የደንበኛ መረጃ፣ ብድር እና መግለጫ።",
                "Odeeffannoo maamilaa, liqii fi ibsa."
            )
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.EXPENSES,
            group = ModuleGroup.UNIVERSAL_CORE,
            title = LocalizedLabel("Expenses", "ወጪዎች", "Baasiiwwan"),
            description = LocalizedLabel(
                "Operating expense logging and categories.",
                "የስራ ወጪዎች መዝገብ እና ምድቦች።",
                "Galmee baasii hojii fi gosa isaanii."
            )
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.REPORTS,
            group = ModuleGroup.UNIVERSAL_CORE,
            title = LocalizedLabel("Profit & Reports", "ትርፍ እና ሪፖርቶች", "Bu'aa fi Gabaasa"),
            description = LocalizedLabel(
                "P&L reports, history, CSV/PDF exports.",
                "የትርፍና ኪሳራ ሪፖርት እና CSV/PDF ማውጣት።",
                "Gabaasa bu'aa fi kasaaraa akkasumas CSV/PDF."
            ),
            ownerOnly = true
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.STAFF_ROLES,
            group = ModuleGroup.UNIVERSAL_CORE,
            title = LocalizedLabel("Staff & Roles", "ሰራተኞች እና ፈቃድ", "Hojjettootaa fi Gahee"),
            description = LocalizedLabel(
                "Owner and cashier permissions with audit trails.",
                "የባለቤት እና ገንዘብ ተቀባይ ፈቃዶች።",
                "Eeyyama abbaa fi kashiyaraa."
            ),
            ownerOnly = true
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.SETTINGS_BACKUP,
            group = ModuleGroup.UNIVERSAL_CORE,
            title = LocalizedLabel("Settings & Backup", "ቅንብሮች እና ባካፕ", "Qindaa'inaa fi Baakaappii"),
            description = LocalizedLabel(
                "Business config, encrypted backup, and sync.",
                "የንግድ ቅንብር፣ የተመሰጠረ ባካፕ እና ሲንክ።",
                "Qindaa'ina daldalaa, baakaappii fi walsimsiisuu."
            ),
            ownerOnly = true
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.SUPPORT,
            group = ModuleGroup.UNIVERSAL_CORE,
            title = LocalizedLabel("Support", "ድጋፍ", "Deeggarsa"),
            description = LocalizedLabel(
                "Tickets, messages, and contact channels.",
                "ቲኬቶች፣ መልዕክቶች እና የመገናኛ መንገዶች።",
                "Tikkeettii, ergaa fi karaalee qunnamtii."
            )
        ),

        // Industry-specific & optional modules
        BusinessModuleSpec(
            id = BusinessModuleId.BATCH_FEFO,
            group = ModuleGroup.CATEGORY_SPECIFIC,
            title = LocalizedLabel("Batches & FEFO", "ባች እና FEFO", "Baachii fi FEFO"),
            description = LocalizedLabel(
                "Batch/lot tracking, manufacturing/expiry dates, FEFO rotation, and recalls.",
                "ባች፣ የማምረቻ/ማብቂያ ቀን፣ FEFO ሽክርክሪት እና ሪኮል መከታተል።",
                "Hordoffii baachii, guyyaa oomishaa/dhumaa, FEFO fi deebisuu."
            )
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.PHARMACY_RX,
            group = ModuleGroup.CATEGORY_SPECIFIC,
            title = LocalizedLabel("Pharmacy & Rx", "ፋርማሲ እና ትዕዛዝ (Rx)", "Faarmaasii fi Rx"),
            description = LocalizedLabel(
                "Prescriptions, patient profiles with privacy lock, dispensing log, controlled ledger.",
                "የዶክተር ትዕዛዝ፣ የታካሚ መረጃ፣ መድሃኒት መስጫ መዝገብ።",
                "Ajaja hakiimaa, iccitii dhukkubsataa, galmee kenniinsa qorichaa."
            )
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.PRODUCT_VARIANTS,
            group = ModuleGroup.CATEGORY_SPECIFIC,
            title = LocalizedLabel("Variants & SKUs", "ዓይነቶች እና SKU", "Gosaalee fi SKU"),
            description = LocalizedLabel(
                "Size, color, shade, style variants with per-variant barcode and stock.",
                "መጠን፣ ቀለም እና ስታይል ዓይነቶች በራሳቸው ባርኮድ እና ክምችት።",
                "Safara, halluu fi isitaayilii baarkoodii fi kuusaa mataa isaaniitiin."
            )
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.SERIAL_WARRANTY,
            group = ModuleGroup.CATEGORY_SPECIFIC,
            title = LocalizedLabel("Serials & Warranty", "ሴሪያል እና ዋስትና", "Seeriyaala fi Waastinaa"),
            description = LocalizedLabel(
                "Serial/IMEI device tracking, purchase dates, and warranty coverage.",
                "የመሳሪያ ሴሪያል/IMEI፣ የግዥ ቀን እና ዋስትና መከታተል።",
                "Seeriyaala/IMEI meeshaa, guyyaa bittaa fi waastinaa hordofi."
            )
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.REPAIR_SERVICE,
            group = ModuleGroup.CATEGORY_SPECIFIC,
            title = LocalizedLabel("Repairs & Service", "ጥገና እና አገልግሎት", "Suphaa fi Tajaajila"),
            description = LocalizedLabel(
                "Repair intake tickets, warranty claims, diagnostics, and status workflow.",
                "የጥገና ቲኬቶች፣ የዋስትና ጥያቄዎች እና ሁኔታ መከታተል።",
                "Galmee suphaa, gaaffii waastinaa fi haala hojii."
            )
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.RESTAURANT_TABLES_ORDERS,
            group = ModuleGroup.CATEGORY_SPECIFIC,
            title = LocalizedLabel("Tables & Kitchen", "ጠረጴዛ እና ኩሽና", "Minjaala fi Kichinii"),
            description = LocalizedLabel(
                "Dining tables, dine-in/takeaway orders, kitchen board, service charge.",
                "ጠረጴዛዎች፣ የመመገቢያ/የሚወሰድ ትዕዛዝ፣ የኩሽና ሰሌዳ።",
                "Minjaalaalee, ajaja mana keessaa/fudhatamuu, boordii kichinii."
            )
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.RECIPES_WASTE,
            group = ModuleGroup.CATEGORY_SPECIFIC,
            title = LocalizedLabel("Recipes & Waste", "አሰራር እና ብክነት", "Qophii fi Badiisa"),
            description = LocalizedLabel(
                "Menu-to-ingredient recipes, consumption deduction, and food waste logs.",
                "የምግብ ንጥረ ነገሮች፣ ፍጆታ ስሌት እና የምግብ ብክነት መዝገብ።",
                "Qabiyyee nyaataa, hir'ina kuusaa fi galmee badiisa nyaataa."
            )
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.CASHIER_SHIFTS,
            group = ModuleGroup.OPTIONAL,
            title = LocalizedLabel("Shifts & Terminals", "ሺፍት እና ካሸር", "Shiftii fi Teerminaalii"),
            description = LocalizedLabel(
                "Multi-terminal cashier shifts, opening cash, and daily reconciliation.",
                "የካሸር ሺፍት፣ መነሻ ገንዘብ እና የቀን ማስታረቂያ።",
                "Shiftii kashiyaraa, maallaqa jalqabaa fi walqixxee guyyaa."
            )
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.PROMOTIONS,
            group = ModuleGroup.OPTIONAL,
            title = LocalizedLabel("Promotions", "ቅናሽ እና ማስተዋወቂያ", "Beeksisa fi Hir'ina"),
            description = LocalizedLabel(
                "Active promotional discount rules and seasonal offers.",
                "የቅናሽ ህጎች እና ወቅታዊ ቅናሾች።",
                "Seera hir'ina gatii fi beeksisa waqtii."
            )
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.PROJECT_SALES,
            group = ModuleGroup.OPTIONAL,
            title = LocalizedLabel("Project Sales", "የፕሮጀክት ሽያጭ", "Gurgurtaa Piroojektii"),
            description = LocalizedLabel(
                "Bulk/partial construction sales linked to customer projects.",
                "ከደንበኛ ፕሮጀክት ጋር የተያያዘ የጅምላ/ከፊል ሽያጭ።",
                "Gurgurtaa piroojektii maamiltootaa waliin walqabate."
            )
        ),
        BusinessModuleSpec(
            id = BusinessModuleId.BOOKSHOP_BUNDLES,
            group = ModuleGroup.OPTIONAL,
            title = LocalizedLabel("ISBN & Bundles", "ISBN እና ስብስቦች", "ISBN fi Tuuta"),
            description = LocalizedLabel(
                "ISBN, author, publisher, academic level, and school supply bundles.",
                "ISBN፣ ደራሲ፣ አሳታሚ እና የትምህርት ዕቃ ስብስቦች።",
                "ISBN, barreessaa, maxxansaa fi tuuta meeshaalee barumsaa."
            )
        )
    )

    private val byId = allModules.associateBy { it.id }

    fun specOf(id: BusinessModuleId): BusinessModuleSpec =
        byId[id] ?: allModules.first()

    fun coreModuleIds(): Set<BusinessModuleId> =
        allModules.filter { it.group == ModuleGroup.UNIVERSAL_CORE }.map { it.id }.toSet()

    fun resolveEnabledModules(
        profile: BusinessCategoryProfile,
        enabledOverrides: Collection<String> = emptyList(),
        disabledOverrides: Collection<String> = emptyList()
    ): Set<BusinessModuleId> {
        val core = coreModuleIds()
        val enabled = mutableSetOf<BusinessModuleId>()
        enabled.addAll(core)
        profile.defaultEnabledModules.mapNotNullTo(enabled) { BusinessModuleId.fromKey(it) }
        enabledOverrides.mapNotNullTo(enabled) { BusinessModuleId.fromKey(it) }
        val disabled = disabledOverrides.mapNotNull { BusinessModuleId.fromKey(it) }.toSet()
        // Core modules cannot be disabled; pharmacy safety Rx module stays enabled for Pharmacy unless explicitly disabled by owner override
        enabled.removeAll { it in disabled && it !in core }
        return enabled
    }

    fun isModuleEnabled(
        moduleId: BusinessModuleId,
        profile: BusinessCategoryProfile,
        enabledOverrides: Collection<String> = emptyList(),
        disabledOverrides: Collection<String> = emptyList()
    ): Boolean = moduleId in resolveEnabledModules(profile, enabledOverrides, disabledOverrides)

    fun toggleableModulesFor(profile: BusinessCategoryProfile): List<BusinessModuleSpec> {
        val allowed = (profile.defaultEnabledModules + profile.availableOptionalModules)
            .mapNotNull { BusinessModuleId.fromKey(it) }
            .toSet()
        return allModules.filter { spec ->
            spec.group != ModuleGroup.UNIVERSAL_CORE &&
                (profile.profileId == "other" || spec.id in allowed)
        }
    }

    fun labelFor(key: String, language: AppLanguage): String =
        BusinessModuleId.fromKey(key)?.let { specOf(it).title.resolve(language) } ?: key
}
