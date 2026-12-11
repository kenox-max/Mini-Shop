package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.core.app.ApplicationProvider
import com.example.core.ai.ProductTranslationService
import com.example.core.finance.UnitConversionCalculator
import com.example.core.firebase.CloudAgent
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppThemeMode
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.stringsFor
import com.example.core.security.ShopSettings
import com.example.core.security.UserRole
import com.example.core.security.VerifyPasswordResult
import com.example.data.local.ExpenseCategorySummary
import com.example.data.local.ExpenseEntity
import com.example.data.local.PendingReconciliationItem
import com.example.data.local.ProductEntity
import com.example.data.local.ProductProfitSummary
import com.example.data.local.ReportSnapshot
import com.example.data.local.SaleEntity
import com.example.data.local.ShopTypeEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.SupportTicketEntity
import com.example.ui.CartLine
import com.example.ui.ReportCalendarMode
import com.example.ui.ReportPeriod
import com.example.ui.TranslationUiState
import com.example.ui.components.CalculatorDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeactivatedAccountScreen
import com.example.ui.screens.DeveloperActivationScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.PosScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.ShopOnboardingScreen
import com.example.ui.screens.SupportScreen
import com.example.ui.theme.MiniShopTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
        assertEquals("Fen Shop", appName)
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

        // Select a listed unit first from the single dropdown, then switch to custom manual unit entry
        composeRule.onNodeWithTag("unit_dropdown_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("unit_option_kilogram").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("unit_dropdown_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("unit_option_custom").performClick()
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
    fun `product dialog dynamically toggles conversion fields and computes 100kg sugar cost and profit`() {
        var savedProduct by mutableStateOf<ProductEntity?>(null)

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ENGLISH)) {
                MiniShopTheme {
                    InventoryScreen(
                        settings = ShopSettings(currency = "ETB"),
                        currentLanguage = AppLanguage.ENGLISH,
                        products = emptyList(),
                        categories = emptyList(),
                        movements = emptyList(),
                        currentRole = UserRole.OWNER,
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

        composeRule.onNodeWithTag("product_name_input").performTextInput("Sugar")

        // When purchase unit == selling unit, conversion input must NOT be shown
        composeRule.onNodeWithTag("product_pieces_per_package_input").assertDoesNotExist()

        // Selecting Selling Unit = Kilogram keeps Purchase Unit synced to Kilogram, so conversion stays hidden
        composeRule.onNodeWithTag("unit_dropdown_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("unit_option_kilogram").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("product_pieces_per_package_input").assertDoesNotExist()

        // Switching Purchase Unit = Package reveals conversion field dynamically
        composeRule.onNodeWithTag("product_purchase_unit_field").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("purchase_unit_option_package").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("product_pieces_per_package_input").performScrollTo().assertIsDisplayed()

        // Enter 100 kg per Package, 10000 ETB total purchase price, 130 ETB/kg selling price
        composeRule.onNodeWithTag("product_pieces_per_package_input").performScrollTo().performTextInput("100")
        composeRule.onNodeWithTag("product_cost_input").performScrollTo().performTextInput("10000")
        composeRule.onNodeWithTag("product_sell_input").performScrollTo().performTextInput("130")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("preview_total_units").performScrollTo().assertTextEquals("100 kg")
        composeRule.onNodeWithTag("preview_cost_per_unit").performScrollTo().assertTextEquals("100.00 ETB")
        composeRule.onNodeWithTag("preview_profit_per_unit").performScrollTo().assertTextEquals("30.00 ETB")
        composeRule.onNodeWithTag("preview_expected_total_profit").performScrollTo().assertTextEquals("3000.00 ETB")

        composeRule.onNodeWithTag("save_product_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        val saved = savedProduct!!
        assertEquals("kilogram", saved.unit)
        assertEquals("package", saved.purchaseUnitId)
        assertEquals(100_000L, saved.piecesPerPackageScaled)
        assertEquals(100, saved.stockQty)
        assertEquals(10_000L, saved.costPriceCents)
        assertEquals(13_000L, saved.sellPriceCents)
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

    @Test
    fun `pos flexible sale mode asks only for custom price uses existing qty and prevents invalid submission`() {
        val sugar = ProductEntity(
            id = 20L,
            name = "Sugar",
            nameEn = "Sugar",
            sku = "SUG-FLEX",
            costPriceCents = 10_000L, // 100 ETB/kg
            sellPriceCents = 13_000L, // 130 ETB/kg
            stockQty = 100,
            stockQtyMilli = 100_000L,
            unit = "kilogram"
        )
        var cart by mutableStateOf<List<CartLine>>(listOf(CartLine(sugar, 1)))
        var checkedOutCartSnapshot: List<CartLine> = emptyList()

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ENGLISH)) {
                MiniShopTheme {
                    PosScreen(
                        settings = ShopSettings(currency = "ETB"),
                        currentRole = UserRole.OWNER,
                        currentLanguage = AppLanguage.ENGLISH,
                        products = listOf(sugar),
                        categories = emptyList(),
                        customers = emptyList(),
                        cart = cart,
                        canUseFlexibleSelling = true,
                        onAddProduct = { p -> cart = cart + CartLine(p, 1) },
                        onUpdateCartQty = { id, nextQty ->
                            cart = cart.mapNotNull {
                                if (it.product.id != id) it
                                else if (nextQty <= 0) null
                                else it.copy(quantity = nextQty, quantityMilli = null)
                            }
                        },
                        onToggleFlexible = { lineId, flexible ->
                            cart = cart.map {
                                if (it.lineId != lineId) it
                                else if (flexible) it.copy(
                                    isFlexible = true,
                                    customPriceCents = it.lineTotalCents,
                                    quantityMilli = it.effectiveQuantityMilli,
                                    isQuantityKnown = true
                                ) else it.copy(
                                    isFlexible = false,
                                    customPriceCents = null,
                                    quantity = UnitConversionCalculator.toCompatInt(it.effectiveQuantityMilli).coerceAtLeast(1),
                                    quantityMilli = null,
                                    isQuantityKnown = true,
                                    portionLabel = ""
                                )
                            }
                        },
                        onUpdateFlexibleLine = { lineId, priceCents, qtyMilli, _, _ ->
                            cart = cart.map {
                                if (it.lineId != lineId) it
                                else it.copy(
                                    isFlexible = true,
                                    customPriceCents = priceCents,
                                    quantityMilli = qtyMilli ?: it.effectiveQuantityMilli,
                                    isQuantityKnown = true
                                )
                            }
                        },
                        onClearCart = { cart = emptyList() },
                        onScanBarcode = {},
                        onCheckout = { _, _, _, _, _, _, _ ->
                            checkedOutCartSnapshot = cart
                        }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Open selling sheet on compact Robolectric width
        composeRule.onNodeWithTag("pos_cart_bar").performClick()
        composeRule.waitForIdle()

        // Switch Sugar line to Flexible Sale -> shows product qty display and ONLY custom selling price field
        composeRule.onNodeWithTag("cart_toggle_flexible_20").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("flex_line_card_20").assertIsDisplayed()
        composeRule.onNodeWithTag("flex_qty_display_20").assertIsDisplayed()

        // Increment quantity using existing cart stepper (1 -> 2) and enter custom total selling price = 250 ETB
        composeRule.onNodeWithTag("cart_qty_inc_20").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("flex_price_input_20").performScrollTo().performTextReplacement("250")
        composeRule.waitForIdle()

        assertEquals(25_000L, cart.single().customPriceCents)
        assertEquals(2_000L, cart.single().effectiveQuantityMilli)

        composeRule.onNodeWithTag("complete_sale_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, checkedOutCartSnapshot.size)
        assertTrue(checkedOutCartSnapshot.single().isFlexible)
        assertEquals(25_000L, checkedOutCartSnapshot.single().customPriceCents)
        assertEquals(2_000L, checkedOutCartSnapshot.single().effectiveQuantityMilli)
    }

    @Test
    fun `onboarding supports optional agent referral and empty submission`() {
        var submittedAgent: CloudAgent? = CloudAgent(id = "placeholder")
        var submittedManualCode = ""
        var submittedShop = ""

        val sampleAgents = listOf(
            CloudAgent(id = "agent_ag01", agentCode = "AG-01", name = "Dawit Agent", active = true)
        )
        val sampleTypes = listOf(
            ShopTypeEntity(typeId = "grocery", name = "Grocery", isActive = true, sortOrder = 1)
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ENGLISH)) {
                MiniShopTheme {
                    ShopOnboardingScreen(
                        email = "owner@shop.et",
                        initialShopName = "",
                        initialOwnerName = "",
                        initialShopType = "Grocery",
                        initialCity = "",
                        initialPhone = "",
                        shopTypes = sampleTypes,
                        activeAgents = sampleAgents,
                        onCompleteSetup = { shop, _, _, _, _, agent, code ->
                            submittedShop = shop
                            submittedAgent = agent
                            submittedManualCode = code
                        },
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_shop_name_input").performScrollTo().performTextInput("Selam Mart")
        composeRule.onNodeWithTag("onboarding_owner_name_input").performScrollTo().performTextInput("Abebe")
        composeRule.onNodeWithTag("onboarding_city_input").performScrollTo().performTextInput("Adama")
        composeRule.onNodeWithTag("onboarding_agent_code_input").performScrollTo().performTextInput("ag-01")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("complete_onboarding_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("Selam Mart", submittedShop)
        assertEquals("AG-01", submittedAgent?.agentCode)
        assertEquals("ag-01", submittedManualCode)
    }

    @Test
    fun `suspended and deactivated lockout screens display distinct status messages`() {
        var status by mutableStateOf("SUSPENDED")
        var reason by mutableStateOf("Pending payment verification")

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ENGLISH)) {
                MiniShopTheme {
                    DeactivatedAccountScreen(
                        email = "shop@example.com",
                        accountStatus = status,
                        statusReason = reason,
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Account Suspended").assertIsDisplayed()
        composeRule.onNodeWithText("Reason: Pending payment verification").assertIsDisplayed()

        status = "INACTIVE"
        reason = "Closed by admin"
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Account Deactivated").assertIsDisplayed()
        composeRule.onNodeWithText("Reason: Closed by admin").assertIsDisplayed()
    }

    @Test
    fun `reports screen displays yesterday chip calendar toggle and ethiopian date range dialog`() {
        var selectedMode by mutableStateOf(ReportCalendarMode.GREGORIAN)
        var appliedCustomRange: Pair<Long?, Long?>? = null
        val now = 1_700_000_000_000L
        val snap = ReportSnapshot(
            startMs = now - 86_400_000L,
            endMs = now,
            grossSalesCents = 10_000L,
            totalDiscountsCents = 0L,
            taxCollectedCents = 0L,
            netSalesCents = 10_000L,
            cogsCents = 7_000L,
            grossProfitCents = 3_000L,
            expensesCents = 500L,
            netProfitCents = 2_500L,
            completedSalesCount = 2,
            refundedSalesCount = 0,
            lowStockCount = 0,
            expiringSoonCount = 0,
            expiredCount = 0,
            inventoryCostValuationCents = 20_000L,
            inventoryRetailValuationCents = 30_000L,
            purchasesCount = 1,
            purchasesTotalCents = 5_000L,
            purchasesPaidCents = 5_000L,
            customerReceivablesCents = 0L,
            supplierPayablesCents = 0L,
            paymentMethodTotals = emptyMap(),
            productProfits = emptyList(),
            expenseByCategory = emptyList(),
            lowStockProducts = emptyList(),
            expiringProducts = emptyList(),
            stockMovementsCount = 3,
            stockInMilli = 5_000L,
            stockOutMilli = 2_000L
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ENGLISH)) {
                MiniShopTheme {
                    ReportsScreen(
                        settings = ShopSettings(currency = "ETB"),
                        period = ReportPeriod.TODAY,
                        snapshot = snap,
                        calendarMode = selectedMode,
                        onSelectCalendarMode = { selectedMode = it },
                        onSelectPeriod = { period, s, e ->
                            if (period == ReportPeriod.CUSTOM) appliedCustomRange = s to e
                        },
                        onExportCsv = {},
                        onExportPdf = {},
                        onBack = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("report_period_YESTERDAY").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_mode_ethiopian").performClick()
        composeRule.waitForIdle()
        assertEquals(ReportCalendarMode.ETHIOPIAN, selectedMode)

        composeRule.onNodeWithTag("report_period_row").performScrollToNode(hasTestTag("report_period_CUSTOM"))
        composeRule.onNodeWithTag("report_period_CUSTOM").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_calendar_ethiopian").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("apply_custom_range_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        val applied = appliedCustomRange
        assertTrue(applied?.first != null && applied.second != null)
        assertTrue(applied!!.first!! <= applied.second!!)

        composeRule.onNodeWithTag("reports_list").performScrollToNode(hasTestTag("inventory_movements_summary_card"))
        composeRule.onNodeWithTag("inventory_movements_summary_card").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h800dp")
    fun `dashboard preserves 111400 ETB sales and KPI values cleanly without clipping across all languages`() {
        var lang by mutableStateOf(AppLanguage.ENGLISH)
        val snap = ReportSnapshot(
            startMs = 1_700_000_000_000L,
            endMs = 1_700_086_399_000L,
            grossSalesCents = 11_140_000L,
            totalDiscountsCents = 0L,
            taxCollectedCents = 0L,
            netSalesCents = 11_140_000L,
            cogsCents = 10_700_000L,
            grossProfitCents = 440_000L,
            expensesCents = 0L,
            netProfitCents = 440_000L,
            completedSalesCount = 2,
            refundedSalesCount = 0,
            lowStockCount = 0,
            expiringSoonCount = 0,
            expiredCount = 0,
            inventoryCostValuationCents = 50_000L,
            inventoryRetailValuationCents = 80_000L,
            purchasesCount = 0,
            purchasesTotalCents = 0L,
            purchasesPaidCents = 0L,
            customerReceivablesCents = 0L,
            supplierPayablesCents = 0L,
            paymentMethodTotals = mapOf("CASH" to 11_140_000L),
            productProfits = emptyList(),
            expenseByCategory = emptyList(),
            lowStockProducts = emptyList(),
            expiringProducts = emptyList(),
            stockMovementsCount = 2,
            stockInMilli = 0L,
            stockOutMilli = 2_000L
        )
        val recentSales = listOf(
            SaleEntity(
                id = 1L,
                receiptNumber = "MS-1001",
                idempotencyKey = "k1",
                customerId = null,
                customerNameSnapshot = null,
                cashierName = "OWNER",
                subtotalCents = 11_140_000L,
                discountCents = 0L,
                totalCents = 11_140_000L,
                totalCostCents = 10_700_000L,
                paymentMethod = "CASH",
                paidCents = 11_140_000L,
                status = "COMPLETED",
                createdAt = 1_700_000_500_000L
            )
        )

        composeRule.setContent {
            val strings = stringsFor(lang)
            CompositionLocalProvider(LocalAppStrings provides strings) {
                MiniShopTheme(language = lang) {
                    Box(modifier = Modifier.width(360.dp)) {
                        DashboardScreen(
                            settings = ShopSettings(shopName = "what to", currency = "ETB"),
                            activeProductCount = 2,
                            todaySnapshot = snap,
                            recentSales = recentSales,
                            currentRole = UserRole.OWNER,
                            currentLanguage = lang,
                            themeMode = AppThemeMode.DARK,
                            onSelectLanguage = { lang = it },
                            onRoleChipClick = {},
                            onNavigate = {},
                            onLoadSampleData = {},
                            onOpenReceipt = {}
                        )
                    }
                }
            }
        }

        // Verify EN -> AM -> OM -> EN preserves exact unclipped financial figures
        listOf(
            AppLanguage.ENGLISH to "New Sale",
            AppLanguage.AMHARIC to "አዲስ ሽያጭ",
            AppLanguage.AFAAN_OROMO to "Gurgurtaa Haaraa",
            AppLanguage.ENGLISH to "New Sale"
        ).forEach { (targetLang, expectedButton) ->
            lang = targetLang
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("hero_today_sales_amount")
                .assertIsDisplayed()
                .assertTextEquals("111400.00 ETB")
            composeRule.onNodeWithText("4400.00 ETB").assertIsDisplayed()
            composeRule.onNodeWithText("2").assertIsDisplayed()
            composeRule.onNodeWithText("0.00 ETB").assertIsDisplayed()
            composeRule.onNodeWithText("what to").assertIsDisplayed()
            composeRule.onNodeWithText(expectedButton).assertIsDisplayed()
        }
    }

    @Test
    fun `reports and expenses localize product names categories and payment methods without changing totals`() {
        var lang by mutableStateOf(AppLanguage.ENGLISH)
        val sugar = ProductEntity(
            id = 5L,
            name = "Sugar",
            nameEn = "Sugar",
            nameAm = "ስኳር",
            nameOm = "Sukkaara",
            sku = "SUG-5",
            costPriceCents = 10_000L,
            sellPriceCents = 13_000L,
            stockQty = 3,
            stockQtyMilli = 3_000L,
            lowStockThreshold = 5,
            unit = "kilogram"
        )
        val snap = ReportSnapshot(
            startMs = 1_700_000_000_000L,
            endMs = 1_700_086_399_000L,
            grossSalesCents = 26_000L,
            totalDiscountsCents = 0L,
            taxCollectedCents = 0L,
            netSalesCents = 26_000L,
            cogsCents = 20_000L,
            grossProfitCents = 6_000L,
            expensesCents = 2_500L,
            netProfitCents = 3_500L,
            completedSalesCount = 1,
            refundedSalesCount = 0,
            lowStockCount = 1,
            expiringSoonCount = 0,
            expiredCount = 0,
            inventoryCostValuationCents = 30_000L,
            inventoryRetailValuationCents = 39_000L,
            purchasesCount = 0,
            purchasesTotalCents = 0L,
            purchasesPaidCents = 0L,
            customerReceivablesCents = 0L,
            supplierPayablesCents = 0L,
            paymentMethodTotals = mapOf("CASH" to 26_000L),
            productProfits = listOf(
                ProductProfitSummary(
                    productId = 5L,
                    productName = "Sugar",
                    unitsSold = 2,
                    revenueCents = 26_000L,
                    cogsCents = 20_000L,
                    sellingUnitId = "kilogram",
                    unitsSoldMilli = 2_000L
                )
            ),
            expenseByCategory = listOf(ExpenseCategorySummary("Rent", 2_500L)),
            lowStockProducts = listOf(sugar),
            expiringProducts = emptyList(),
            stockMovementsCount = 1,
            stockInMilli = 0L,
            stockOutMilli = 2_000L,
            recentMovements = listOf(
                StockMovementEntity(
                    id = 1L,
                    productId = 5L,
                    productNameSnapshot = "Sugar",
                    deltaQty = -2,
                    deltaQtyMilli = -2_000L,
                    balanceAfter = 3,
                    balanceAfterMilli = 3_000L,
                    reason = "SALE",
                    referenceId = "MS-1",
                    actorRole = "OWNER",
                    note = "",
                    createdAt = 1_700_000_500_000L
                )
            )
        )

        composeRule.setContent {
            val strings = stringsFor(lang)
            CompositionLocalProvider(LocalAppStrings provides strings) {
                MiniShopTheme(language = lang) {
                    ReportsScreen(
                        settings = ShopSettings(currency = "ETB"),
                        period = ReportPeriod.TODAY,
                        snapshot = snap,
                        currentLanguage = lang,
                        products = listOf(sugar),
                        onSelectPeriod = { _, _, _ -> },
                        onExportCsv = {},
                        onExportPdf = {},
                        onBack = {}
                    )
                }
            }
        }

        val expectations = listOf(
            Triple(AppLanguage.ENGLISH, "Sugar", "Rent"),
            Triple(AppLanguage.AMHARIC, "ስኳር", "ኪራይ"),
            Triple(AppLanguage.AFAAN_OROMO, "Sukkaara", "Kiraa"),
            Triple(AppLanguage.ENGLISH, "Sugar", "Rent")
        )
        expectations.forEach { (targetLang, expectedProduct, expectedExpenseCategory) ->
            lang = targetLang
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("reports_list").performScrollToNode(androidx.compose.ui.test.hasText("35.00 ETB"))
            composeRule.onNodeWithText("35.00 ETB").assertIsDisplayed()
            composeRule.onNodeWithTag("reports_list").performScrollToNode(androidx.compose.ui.test.hasText(expectedExpenseCategory))
            composeRule.onNodeWithText(expectedExpenseCategory).assertIsDisplayed()
            composeRule.onNodeWithTag("reports_list").performScrollToNode(androidx.compose.ui.test.hasText(expectedProduct))
            composeRule.onNodeWithText(expectedProduct).assertIsDisplayed()
        }
    }

    @Test
    fun `expenses screen localizes category and payment method while keeping identical amounts across languages`() {
        var lang by mutableStateOf(AppLanguage.ENGLISH)
        val expenses = listOf(
            ExpenseEntity(
                id = 1L,
                category = "Rent",
                description = "Shop rent",
                amountCents = 25_000L,
                paymentMethod = "CASH",
                incurredAt = 1_700_000_500_000L
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides stringsFor(lang)) {
                MiniShopTheme(language = lang) {
                    ExpensesScreen(
                        currency = "ETB",
                        expenses = expenses,
                        onAddExpense = { _, _, _, _, _, _ -> },
                        onBack = {}
                    )
                }
            }
        }

        listOf(
            AppLanguage.ENGLISH to "Rent",
            AppLanguage.AMHARIC to "ኪራይ",
            AppLanguage.AFAAN_OROMO to "Kiraa",
            AppLanguage.ENGLISH to "Rent"
        ).forEach { (targetLang, expectedCategory) ->
            lang = targetLang
            composeRule.waitForIdle()
            composeRule.onNodeWithText(expectedCategory).assertIsDisplayed()
            composeRule.onNodeWithText("-250.00 ETB").assertIsDisplayed()
        }
    }
}
