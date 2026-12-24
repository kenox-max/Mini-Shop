package com.example.core.security

import com.example.core.i18n.AppLanguage

/**
 * Trilingual (English / Amharic / Afaan Oromo) labels for Employee Management,
 * Custom Roles, Permissions, Branches, and Departments.
 */
object StaffStrings {
    private fun tr(en: String, am: String, om: String, lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> en
        AppLanguage.AMHARIC -> am
        AppLanguage.AFAAN_OROMO -> om
    }

    fun employeesAndRolesTitle(lang: AppLanguage) = tr("Employees & Roles", "ሰራተኞች እና ሚናዎች", "Hojjettootaa fi Gahee", lang)
    fun tabEmployees(lang: AppLanguage) = tr("Employees", "ሰራተኞች", "Hojjettoota", lang)
    fun tabRoles(lang: AppLanguage) = tr("Custom Roles", "ሚናዎች", "Gaheewwan", lang)
    fun tabOrg(lang: AppLanguage) = tr("Branches & Depts", "ቅርንጫፍ እና ክፍል", "Damee fi Kutaa", lang)

    fun addEmployee(lang: AppLanguage) = tr("Invite Employee", "ሰራተኛ ጋብዝ", "Hojjetaa Afeeri", lang)
    fun createRole(lang: AppLanguage) = tr("Create Role", "ሚና ፍጠር", "Gahee Uumi", lang)
    fun editRole(lang: AppLanguage) = tr("Edit Role", "ሚና አስተካክል", "Gahee Gulaali", lang)
    fun duplicateRole(lang: AppLanguage) = tr("Duplicate", "ቅጂ ፍጠር", "Garagalchi", lang)
    fun deleteRole(lang: AppLanguage) = tr("Delete", "አጥፋ", "Haqi", lang)
    fun roleInUseWarning(lang: AppLanguage) = tr(
        "Reassign employees before deleting this role.",
        "ይህን ሚና ከማጥፋትዎ በፊት ሰራተኞችን ወደ ሌላ ሚና ይቀይሩ።",
        "Gahee kana haquun dura hojjettoota gara gahee biraatti jijjiiraa.",
        lang
    )

    fun fullNameLabel(lang: AppLanguage) = tr("Full Name", "ሙሉ ስም", "Maqaa Guutuu", lang)
    fun emailLabel(lang: AppLanguage) = tr("Google Email / Username", "ኢሜይል / መለያ", "Imeelii Google", lang)
    fun roleLabel(lang: AppLanguage) = tr("Assigned Role", "የተመደበ ሚና", "Gahee Ramadame", lang)
    fun roleNameLabel(lang: AppLanguage) = tr("Role Name", "የሚና ስም", "Maqaa Gahee", lang)
    fun descriptionLabel(lang: AppLanguage) = tr("Description", "መግለጫ", "Ibsa", lang)
    fun branchOptionalLabel(lang: AppLanguage) = tr("Branch (optional)", "ቅርንጫፍ (አማራጭ)", "Damee (filannoo)", lang)
    fun deptOptionalLabel(lang: AppLanguage) = tr("Department (optional)", "ክፍል (አማራጭ)", "Kutaa (filannoo)", lang)
    fun noneOption(lang: AppLanguage) = tr("None / Entire Business", "ምንም / ሙሉ ንግድ", "Homaa / Daldala Guutuu", lang)

    fun statusActive(lang: AppLanguage) = tr("Active", "ንቁ", "Hojjechaa", lang)
    fun statusInvited(lang: AppLanguage) = tr("Invited", "ተጋብዟል", "Afeerame", lang)
    fun statusDeactivated(lang: AppLanguage) = tr("Deactivated", "ተዘግቷል", "Cufame", lang)
    fun statusSuspended(lang: AppLanguage) = tr("Suspended", "ታግዷል", "Dhorkame", lang)

    fun activate(lang: AppLanguage) = tr("Activate", "አንቃ", "Bani", lang)
    fun deactivate(lang: AppLanguage) = tr("Deactivate", "ዝጋ", "Cufi", lang)
    fun suspend(lang: AppLanguage) = tr("Suspend", "አግድ", "Dhorki", lang)
    fun changeRole(lang: AppLanguage) = tr("Change Role", "ሚና ቀይር", "Gahee Jijjiiri", lang)
    fun activityHistory(lang: AppLanguage) = tr("Activity", "እንቅስቃሴ", "Sochii", lang)

    fun independentAccountNote(lang: AppLanguage) = tr(
        "Employees sign in with their own Google account on their own device. Never share the owner's credentials.",
        "ሰራተኞች በራሳቸው Google መለያ እና ስልክ ይገባሉ። የባለቤት ይለፍ ቃል በፍጹም አያጋሩ።",
        "Hojjettoonni herrega Google mataa isaaniitiin bilbila isaanii irraa seenu.",
        lang
    )
    fun accessDeniedTitle(lang: AppLanguage) = tr("Access Restricted", "መዳረሻ ተገድቧል", "Hayyamni Daangeffame", lang)
    fun accessDeniedBody(lang: AppLanguage) = tr(
        "Your assigned role does not include permission for this section.",
        "የተመደበልዎ ሚና ለዚህ ክፍል ፈቃድ የለውም።",
        "Gaheen isiniif ramadame kutaa kanaaf eeyyama hin qabu.",
        lang
    )
    fun branchesTitle(lang: AppLanguage) = tr("Branches (optional)", "ቅርንጫፎች (አማራጭ)", "Dameewwan (filannoo)", lang)
    fun departmentsTitle(lang: AppLanguage) = tr("Departments (optional)", "ክፍሎች (አማራጭ)", "Kutaalee (filannoo)", lang)
    fun addBranch(lang: AppLanguage) = tr("Add Branch", "ቅርንጫፍ ጨምር", "Damee Dabali", lang)
    fun addDepartment(lang: AppLanguage) = tr("Add Department", "ክፍል ጨምር", "Kutaa Dabali", lang)
    fun employeeModeBanner(lang: AppLanguage) = tr("Employee Access", "የሰራተኛ መዳረሻ", "Seensa Hojjetaa", lang)
    fun save(lang: AppLanguage) = tr("Save", "አስቀምጥ", "Olkaa'i", lang)
    fun cancel(lang: AppLanguage) = tr("Cancel", "ሰርዝ", "Haqi", lang)
    fun back(lang: AppLanguage) = tr("Back", "ተመለስ", "Deebi'i", lang)
}
