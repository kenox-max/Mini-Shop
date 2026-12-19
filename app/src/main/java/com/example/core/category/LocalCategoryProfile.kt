package com.example.core.category

import androidx.compose.runtime.staticCompositionLocalOf

val LocalCategoryProfile = staticCompositionLocalOf {
    CategoryProfileRegistry.defaultProfile()
}
