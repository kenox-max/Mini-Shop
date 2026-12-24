package com.example.core.category

import com.example.core.i18n.AppLanguage

/**
 * Trilingual (English / Amharic / Afaan Oromo) labels for dynamic category modules,
 * dashboards, workflows, and validation messages. Keeps AppStrings.kt focused and small.
 */
object ModuleStrings {
    fun tr(en: String, am: String, om: String, language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> en
        AppLanguage.AMHARIC -> am
        AppLanguage.AFAAN_OROMO -> om
    }

    fun sectionCore(lang: AppLanguage) = tr("Core Operations", "ዋና ስራዎች", "Hojiiwwan Ijoo", lang)
    fun sectionIndustry(lang: AppLanguage) = tr("Industry Workspace", "የዘርፍ መሳሪያዎች", "Meeshaalee Damee", lang)
    fun sectionOptional(lang: AppLanguage) = tr("Optional Modules", "ተጨማሪ ሞጁሎች", "Moojuloolee Filannoo", lang)
    fun sectionAdmin(lang: AppLanguage) = tr("Support & Administration", "ድጋፍ እና አስተዳደር", "Deeggarsaa fi Bulchiinsa", lang)

    fun configureModulesTitle(lang: AppLanguage) = tr("Business Modules & Config", "የንግድ ሞጁሎች እና ቅንብር", "Moojuloolee fi Qindaa'ina", lang)
    fun configureModulesSubtitle(lang: AppLanguage) = tr(
        "Activate only the features your business needs. Core modules remain enabled.",
        "ለንግድዎ የሚያስፈልጉ ባህሪያትን ብቻ ያብሩ። ዋና ሞጁሎች ሁልጊዜ ክፍት ናቸው።",
        "Amaloota daldala keessaniif barbaachisan qofa banaa. Moojulooleen ijoon yeroo hunda ni hojjetu.",
        lang
    )

    fun back(lang: AppLanguage) = tr("Back", "ተመለስ", "Deebi'i", lang)
    fun add(lang: AppLanguage) = tr("Add", "ጨምር", "Dabali", lang)
    fun save(lang: AppLanguage) = tr("Save", "አስቀምጥ", "Olkaa'i", lang)
    fun cancel(lang: AppLanguage) = tr("Cancel", "ሰርዝ", "Haqi", lang)
    fun delete(lang: AppLanguage) = tr("Delete", "አጥፋ", "Haqi", lang)
    fun emptyState(lang: AppLanguage) = tr("No records yet. Tap Add to get started.", "ምንም መዝገብ የለም። ለመጀመር ጨምርን ይጫኑ።", "Galmeen hin jiru. Jalqabuuf Dabali tuqi.", lang)

    // Pharmacy
    fun pharmacyTitle(lang: AppLanguage) = tr("Pharmacy & FEFO", "ፋርማሲ እና FEFO", "Faarmaasii fi FEFO", lang)
    fun tabBatches(lang: AppLanguage) = tr("Batches (FEFO)", "ባች (FEFO)", "Baachii (FEFO)", lang)
    fun tabPrescriptions(lang: AppLanguage) = tr("Prescriptions", "የዶክተር ትዕዛዝ", "Ajaja Hakiimaa", lang)
    fun tabPatients(lang: AppLanguage) = tr("Patients", "ታካሚዎች", "Dhukkubsattoota", lang)
    fun pharmacySafetyNote(lang: AppLanguage) = tr(
        "Safety: Expired or recalled batches cannot be dispensed. Rx approval requires Owner authorization. Software does not replace clinical judgment.",
        "ደህንነት፡ ጊዜው ያለፈበት ወይም የተመለሰ ባች አይሸጥም። የዶክተር ትዕዛዝ የባለቤት ፈቃድ ይፈልጋል።",
        "Nageenya: Baachiin yeroon irra darbe hin kennamu. Ajajni hakiimaa eeyyama abbaa barbaada.",
        lang
    )
    fun batchRecall(lang: AppLanguage) = tr("Recall", "ሪኮል", "Deebisuu", lang)
    fun batchExpired(lang: AppLanguage) = tr("EXPIRED", "ጊዜው ያለፈበት", "Yeroon Darbe", lang)
    fun batchActive(lang: AppLanguage) = tr("ACTIVE", "ንቁ", "Hojjechaa", lang)
    fun privacyMasked(lang: AppLanguage) = tr("Privacy masked", "ግላዊነት የተጠበቀ", "Iccitiin Eegame", lang)
    fun approveRx(lang: AppLanguage) = tr("Approve", "አጽድቅ", "Mirkaneessi", lang)
    fun dispenseRx(lang: AppLanguage) = tr("Dispense", "ስጥ", "Kenni", lang)
    fun returnRx(lang: AppLanguage) = tr("Return", "መልስ", "Deebisi", lang)
    fun controlledTag(lang: AppLanguage) = tr("Controlled", "ቁጥጥር የሚደረግበት", "To'atamaa", lang)

    // Electronics
    fun electronicsTitle(lang: AppLanguage) = tr("Serials, Warranty & Repairs", "ሴሪያል፣ ዋስትና እና ጥገና", "Seeriyaala, Waastinaa fi Suphaa", lang)
    fun tabSerials(lang: AppLanguage) = tr("Serials / IMEI", "ሴሪያል / IMEI", "Seeriyaala / IMEI", lang)
    fun tabRepairs(lang: AppLanguage) = tr("Repairs", "ጥገና", "Suphaa", lang)
    fun warrantyClaim(lang: AppLanguage) = tr("Warranty Claim", "የዋስትና ጥያቄ", "Gaaffii Waastinaa", lang)
    fun inStock(lang: AppLanguage) = tr("In Stock", "በክምችት", "Kuusaa Keessa", lang)
    fun sold(lang: AppLanguage) = tr("Sold", "ተሽጧል", "Gurgurame", lang)

    // Variants
    fun variantsTitle(lang: AppLanguage) = tr("Product Variants & SKUs", "የእቃ ዓይነቶች እና SKU", "Gosaalee fi SKU", lang)
    fun sizeLabel(lang: AppLanguage) = tr("Size", "መጠን", "Safara", lang)
    fun colorShadeLabel(lang: AppLanguage) = tr("Color / Shade", "ቀለም", "Halluu", lang)
    fun styleLabel(lang: AppLanguage) = tr("Style / Model", "ስታይል / ሞዴል", "Isitaayilii", lang)
    fun seasonLabel(lang: AppLanguage) = tr("Season / Line", "ወቅት / መስመር", "Waqtii / Sarara", lang)

    // Restaurant
    fun restaurantTitle(lang: AppLanguage) = tr("Tables, Kitchen & Waste", "ጠረጴዛ፣ ኩሽና እና ብክነት", "Minjaala, Kichinii fi Badiisa", lang)
    fun tabOrders(lang: AppLanguage) = tr("Kitchen Orders", "የኩሽና ትዕዛዝ", "Ajaja Kichinii", lang)
    fun tabTables(lang: AppLanguage) = tr("Tables", "ጠረጴዛዎች", "Minjaalaalee", lang)
    fun tabRecipes(lang: AppLanguage) = tr("Recipes", "አሰራር", "Qophii", lang)
    fun tabWaste(lang: AppLanguage) = tr("Waste", "ብክነት", "Badiisa", lang)
    fun dineIn(lang: AppLanguage) = tr("Dine-In", "እዚህ የሚበላ", "Mana Keessaa", lang)
    fun takeaway(lang: AppLanguage) = tr("Takeaway", "የሚወሰድ", "Fudhatamuu", lang)

    // Shifts & Promos
    fun shiftsTitle(lang: AppLanguage) = tr("Shifts & Promotions", "ሺፍት እና ማስተዋወቂያ", "Shiftii fi Beeksisa", lang)
    fun tabShifts(lang: AppLanguage) = tr("Cashier Shifts", "የካሸር ሺፍት", "Shiftii Kashiyaraa", lang)
    fun tabPromos(lang: AppLanguage) = tr("Promotions", "ቅናሾች", "Hir'ina Gatii", lang)
    fun openShift(lang: AppLanguage) = tr("Open Shift", "ሺፍት ክፈት", "Shiftii Bani", lang)
    fun closeShift(lang: AppLanguage) = tr("Close & Reconcile", "ዝጋ እና አስታርቅ", "Cufi fi Walqixxeessi", lang)
    fun varianceLabel(lang: AppLanguage) = tr("Variance", "ልዩነት", "Garaagarummaa", lang)

    // Dashboard widgets
    fun widgetPharmacyTitle(lang: AppLanguage) = tr("Pharmacy Operations", "የፋርማሲ ስራዎች", "Hojiiwwan Faarmaasii", lang)
    fun widgetElectronicsTitle(lang: AppLanguage) = tr("Devices & Repairs", "መሳሪያዎች እና ጥገና", "Meeshaalee fi Suphaa", lang)
    fun widgetVariantsTitle(lang: AppLanguage) = tr("Variants & SKUs", "ዓይነቶች እና SKU", "Gosaalee fi SKU", lang)
    fun widgetRestaurantTitle(lang: AppLanguage) = tr("Kitchen & Dining", "ኩሽና እና ጠረጴዛ", "Kichinii fi Minjaala", lang)
    fun widgetShiftsTitle(lang: AppLanguage) = tr("Shifts & Promotions", "ሺፍት እና ቅናሾች", "Shiftii fi Beeksisa", lang)
    fun widgetHardwareTitle(lang: AppLanguage) = tr("Bulk & Project Sales", "ጅምላ እና ፕሮጀክት ሽያጭ", "Gurgurtaa Piroojektii", lang)
    fun widgetBookshopTitle(lang: AppLanguage) = tr("Books & Bundles", "መጽሃፍት እና ስብስቦች", "Kitaabotaa fi Tuuta", lang)
    fun widgetOtherTitle(lang: AppLanguage) = tr("Custom Business Profile", "የተበጀ የንግድ ቅንብር", "Qindaa'ina Daldalaa", lang)
    fun openWorkspace(lang: AppLanguage) = tr("Open", "ክፈት", "Bani", lang)
    fun regulatoryTitle(lang: AppLanguage) = tr("Regulatory Notes", "የቁጥጥር ማስታወሻ", "Yaadannoo To'annoo", lang)
    fun serviceChargeLabel(lang: AppLanguage) = tr("Service Charge (%)", "የአገልግሎት ክፍያ (%)", "Kaffaltii Tajaajilaa (%)", lang)
    fun terminalLabel(lang: AppLanguage) = tr("Default Terminal Name", "ተርሚናል ስም", "Maqaa Teerminaalii", lang)
    fun customAttrTitle(lang: AppLanguage) = tr("Custom Product Fields (comma-separated)", "ተጨማሪ መስኮች (በኮማ)", "Dirreewwan Dabalataa", lang)
}
