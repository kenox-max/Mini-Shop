package com.example.core.category

import androidx.compose.runtime.staticCompositionLocalOf

val LocalCategoryProfile = staticCompositionLocalOf {
    CategoryProfileRegistry.defaultProfile()
}

val LocalEnabledModules = staticCompositionLocalOf<Set<BusinessModuleId>> {
    BusinessModuleRegistry.resolveEnabledModules(CategoryProfileRegistry.defaultProfile())
}
