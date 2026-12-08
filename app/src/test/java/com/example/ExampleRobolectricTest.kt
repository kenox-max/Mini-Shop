package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.core.app.ApplicationProvider
import com.example.core.ai.ProductTranslationService
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppThemeMode
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.stringsFor
import com.example.core.security.ShopSettings
import com.example.core.security.UserRole
import com.example.core.security.VerifyPasswordResult
import com.example.data.local.ProductEntity
import com.example.data.local.SupportTicketEntity
import com.example.ui.CartLine
import com.example.ui.TranslationUiState
import com.example.ui.components.CalculatorDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeveloperActivationScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.PosScreen
import com.example.ui.screens.SupportScreen
import com.example.ui.theme.MiniShopTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Mini Shop", appName)
    }

    @Test
    fun `dashboard translates immediately across english amharic and afaan oromo`() {
        var lang by mutableStateOf(AppLanguage.ENGLISH)
        composeRule.setContent {
            val strings = stringsFor(lang)
            CompositionLocalProvider(LocalAppStrings provides strings) {
                MiniShopTheme {
                    DashboardScreen(
                        settings = com.example.core.security.ShopSettings(shopName = "Addis Mart"),
                        activeProductCount = 0,
                        todaySnapshot = null,
                        recentSales = emptyList(),
                        currentRole = UserRole.OWNER,
                        currentLanguage = lang,
                        themeMode = AppThemeMode.LIGHT,
                        onSelectLanguage = { lang = it },
                        onRoleChipClick = {},
                        onNavigate = {},
                        onLoadSampleData = {},
                        onOpenReceipt = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("New Sale").assertIsDisplayed()

        composeRule.onNodeWithTag("language_pill").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lang_option_am").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("አዲስ ሽያጭ").assertIsDisplayed()

        composeRule.onNodeWithTag("language_pill").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lang_option_om").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Gurgurtaa Haaraa").assertIsDisplayed()
    }

    @Test
    fun `calculator computes shop arithmetic accurately in UI`() {
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ENGLISH)) {
                MiniShopTheme {
                    CalculatorDialog(currency = "ETB", onDismiss = {})
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calc_key_2").performClick()
        composeRule.onNodeWithTag("calc_key_5").performClick()
        composeRule.onNodeWithTag("calc_key_×").performClick()
        composeRule.onNodeWithTag("calc_key_4").performClick()
        composeRule.onNodeWithTag("calc_key_=").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calc_result_text").assertTextEquals("100")
    }

    @Test
    fun `developer activation screen invokes activation callback`() {
        var activated = false
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ENGLISH)) {
                MiniShopTheme {
                    DeveloperActivationScreen(
                        deviceActivationId = "TEST-DEV-001",
                        currentLanguage = AppLanguage.ENGLISH,
                        themeMode = AppThemeMode.LIGHT,
                        onSelectLanguage = {},
                        onToggleTheme = {},
                        onActivate = { pwd ->
                            if (pwd == "MMHkng@123") {
                                activated = true
                                VerifyPasswordResult.Success
                            } else {
                                VerifyPasswordResult.WrongPassword(4)
                            }
                        }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dev_activation_input").performTextInput("MMHkng@123")
        composeRule.onNodeWithTag("dev_activation_submit").performClick()
        composeRule.waitForIdle()
        assertTrue(activated)
    }

    @Test
    fun `product dialog auto translates on input without clicking button and supports unit list and manual unit`() {
        val translationService = ProductTranslationService()
        var translationState by mutableStateOf<TranslationUiState>(TranslationUiState.Idle)
        var savedProduct by mutableStateOf<ProductEntity?>(null)
        var autoTriggeredQuery = ""

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ENGLISH)) {
                MiniShopTheme {
                    InventoryScreen(
                        settings = ShopSettings(),
                        currentLanguage = AppLanguage.ENGLISH,
                        products = emptyList(),
                        categories = emptyList(),
                        movements = emptyList(),
                        currentRole = UserRole.OWNER,
                        translationState = translationState,
                        onAutoTranslate = { query ->
                            autoTriggeredQuery = query
                            translationService.matchLocalGlossary(query)?.let {
                                translationState = TranslationUiState.Success(it)
                            }
                        },
                        onResetTranslationState = { translationState = TranslationUiState.Idle },
                        onSaveProduct = { savedProduct = it },
                        onToggleActive = {},
                        onSaveCategory = {},
                        onAdjustStock = { _, _, _, _ -> }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_product_fab").performClick()
        composeRule.waitForIdle()

        // Type product name without pressing the Auto-Translate button
        composeRule.onNodeWithTag("product_name_input").performTextInput("Sugar")
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.waitForIdle()

        assertEquals("Sugar", autoTriggeredQuery)
        composeRule.onNodeWithTag("product_name_am_input").assertTextEquals("አማርኛ", "ስኳር")
        composeRule.onNodeWithTag("product_name_om_input").assertTextEquals("Afaan Oromoo", "Sukkaara")

        // Select a listed unit first, then switch to custom manual unit entry
        composeRule.onNodeWithTag("unit_chip_kg")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("unit_chip_custom")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("product_unit_input")
            .performScrollTo()
            .performTextInput("crate")
        composeRule.onNodeWithTag("product_sell_input")
            .performScrollTo()
            .performTextInput("120")
        composeRule.onNodeWithTag("save_product_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        assertEquals("crate", savedProduct?.unit)
        assertEquals("ስኳር", savedProduct?.nameAm)
    }

    @Test
    fun `support screen submits problem ticket and displays developer solution`() {
        var tickets by mutableStateOf(
            listOf(
                SupportTicketEntity(
                    id = 1L,
                    ticketCode = "SUP-101",
                    deviceId = "AND-1234",
                    shopName = "Mini Shop",
                    category = "LICENSE",
                    subject = "Renewal help",
                    message = "How do I renew my license?",
                    status = "SOLVED",
                    developerSolution = "Paste the signed token in License & Ed25519 Verification."
                )
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ENGLISH)) {
                MiniShopTheme {
                    SupportScreen(
                        deviceId = "AND-1234",
                        initialPortalUrl = "",
                        tickets = tickets,
                        onCopyDeviceId = {},
                        onSubmitTicket = { url, cat, subj, msg ->
                            tickets = tickets + SupportTicketEntity(
                                id = 2L,
                                ticketCode = "SUP-102",
                                deviceId = "AND-1234",
                                shopName = "Mini Shop",
                                category = cat,
                                subject = subj,
                                message = msg,
                                portalUrl = url
                            )
                        },
                        onSyncReplies = {},
                        onShareTicket = {},
                        onSaveManualSolution = { _, _ -> },
                        onDeleteTicket = {},
                        onBack = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("support_subject_input").performScrollTo().performTextInput("Printer setup")
        composeRule.onNodeWithTag("support_message_input").performScrollTo().performTextInput("Bluetooth printer not showing")
        composeRule.onNodeWithTag("submit_support_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(2, tickets.size)
        composeRule.onNodeWithTag("support_list").performScrollToNode(hasTestTag("support_ticket_card_SUP-101"))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Paste the signed token in License & Ed25519 Verification.").assertIsDisplayed()
    }

    @Test
    fun `pos item click opens selling section without auto incrementing pcs on repeat clicks`() {
        val sampleProduct = ProductEntity(
            id = 10L,
            name = "Sugar",
            nameEn = "Sugar",
            sku = "SUG-1",
            costPriceCents = 7000L,
            sellPriceCents = 8500L,
            stockQty = 15,
            unit = "kg"
        )
        var cart by mutableStateOf(emptyList<CartLine>())
        var addCalls = 0

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ENGLISH)) {
                MiniShopTheme {
                    PosScreen(
                        settings = ShopSettings(currency = "ETB"),
                        currentRole = UserRole.OWNER,
                        currentLanguage = AppLanguage.ENGLISH,
                        products = listOf(sampleProduct),
                        categories = emptyList(),
                        customers = emptyList(),
                        cart = cart,
                        onAddProduct = { p ->
                            addCalls++
                            val idx = cart.indexOfFirst { it.product.id == p.id }
                            cart = if (idx >= 0) {
                                cart.toMutableList().apply {
                                    this[idx] = this[idx].copy(quantity = this[idx].quantity + 1)
                                }
                            } else {
                                cart + CartLine(p, 1)
                            }
                        },
                        onUpdateCartQty = { id, nextQty ->
                            cart = cart.mapNotNull {
                                if (it.product.id != id) it
                                else if (nextQty <= 0) null
                                else it.copy(quantity = nextQty)
                            }
                        },
                        onClearCart = { cart = emptyList() },
                        onScanBarcode = {},
                        onCheckout = { _, _, _, _, _, _, _ -> }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_product_10").performClick()
        composeRule.waitForIdle()

        assertEquals(1, addCalls)
        assertEquals(1, cart.single().quantity)
        composeRule.onNodeWithTag("pos_selling_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("cart_qty_value_10").assertTextEquals("1")

        // Dismiss sheet and tap product card again: should re-open selling sheet without incrementing pcs
        composeRule.onNodeWithTag("pos_selling_sheet").performTouchInput { swipeDown() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_product_10").performClick()
        composeRule.waitForIdle()
        assertEquals(1, addCalls)
        assertEquals(1, cart.single().quantity)
        composeRule.onNodeWithTag("pos_selling_sheet").assertIsDisplayed()

        // Quantity adjustment inside the uprisen selling sheet still works
        composeRule.onNodeWithTag("cart_qty_inc_10").performClick()
        composeRule.waitForIdle()
        assertEquals(2, cart.single().quantity)
        composeRule.onNodeWithTag("cart_qty_value_10").assertTextEquals("2")
    }
}
