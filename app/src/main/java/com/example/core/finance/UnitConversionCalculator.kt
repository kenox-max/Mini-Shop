package com.example.core.finance

import java.math.BigDecimal
import java.math.RoundingMode

data class PackageConversionResult(
    val packageQuantity: BigDecimal,
    val piecesPerPackage: BigDecimal,
    val totalPiecesPurchased: BigDecimal,
    val totalSellingUnitsRounded: Int,
    val purchasePricePerPackageCents: Long,
    val totalPurchaseCostCents: Long,
    val exactCostPerPieceCents: BigDecimal,
    val costPerPieceCentsRounded: Long,
    val sellingPricePerPieceCents: Long,
    val exactProfitPerPieceCents: BigDecimal,
    val profitPerPieceCentsRounded: Long,
    val expectedTotalProfitCents: Long
)

object UnitConversionCalculator {
    private val HUNDRED = BigDecimal(100)

    fun calculate(
        packageQuantity: BigDecimal,
        piecesPerPackage: BigDecimal,
        purchasePricePerPackageCents: Long,
        sellingPricePerPieceCents: Long
    ): PackageConversionResult {
        val safeQty = if (packageQuantity > BigDecimal.ZERO) packageQuantity else BigDecimal.ZERO
        val safePiecesPerPkg = if (piecesPerPackage > BigDecimal.ZERO) piecesPerPackage else BigDecimal.ONE
        val safePkgCostCents = purchasePricePerPackageCents.coerceAtLeast(0L)
        val safeSellPriceCents = sellingPricePerPieceCents.coerceAtLeast(0L)

        val totalPieces = safeQty.multiply(safePiecesPerPkg)
        val totalSellingUnitsInt = totalPieces.setScale(0, RoundingMode.HALF_UP).toInt().coerceAtLeast(0)

        val pkgCostBd = BigDecimal(safePkgCostCents)
        val totalCostBd = safeQty.multiply(pkgCostBd)
        val totalCostCents = totalCostBd.setScale(0, RoundingMode.HALF_UP).toLong()

        val exactCostPerPiece = pkgCostBd.divide(safePiecesPerPkg, 6, RoundingMode.HALF_UP)
        val costPerPieceRounded = exactCostPerPiece.setScale(0, RoundingMode.HALF_UP).toLong()

        val sellPriceBd = BigDecimal(safeSellPriceCents)
        val exactProfitPerPiece = sellPriceBd.subtract(exactCostPerPiece)
        val profitPerPieceRounded = exactProfitPerPiece.setScale(0, RoundingMode.HALF_UP).toLong()

        val totalExpectedRevenueBd = totalPieces.multiply(sellPriceBd)
        val expectedTotalProfitCents = totalExpectedRevenueBd
            .subtract(totalCostBd)
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()

        return PackageConversionResult(
            packageQuantity = safeQty,
            piecesPerPackage = safePiecesPerPkg,
            totalPiecesPurchased = totalPieces.stripTrailingZeros(),
            totalSellingUnitsRounded = totalSellingUnitsInt,
            purchasePricePerPackageCents = safePkgCostCents,
            totalPurchaseCostCents = totalCostCents,
            exactCostPerPieceCents = exactCostPerPiece,
            costPerPieceCentsRounded = costPerPieceRounded,
            sellingPricePerPieceCents = safeSellPriceCents,
            exactProfitPerPieceCents = exactProfitPerPiece,
            profitPerPieceCentsRounded = profitPerPieceRounded,
            expectedTotalProfitCents = expectedTotalProfitCents
        )
    }

    fun calculateFromTotalPurchase(
        packageQuantity: BigDecimal,
        piecesPerPackage: BigDecimal,
        totalPurchaseCostCents: Long,
        sellingPricePerPieceCents: Long
    ): PackageConversionResult {
        val safeQty = if (packageQuantity > BigDecimal.ZERO) packageQuantity else BigDecimal.ZERO
        val safePiecesPerPkg = if (piecesPerPackage > BigDecimal.ZERO) piecesPerPackage else BigDecimal.ONE
        val safeTotalCostCents = totalPurchaseCostCents.coerceAtLeast(0L)
        val safeSellPriceCents = sellingPricePerPieceCents.coerceAtLeast(0L)

        val totalPieces = safeQty.multiply(safePiecesPerPkg)
        val totalSellingUnitsInt = totalPieces.setScale(0, RoundingMode.HALF_UP).toInt().coerceAtLeast(0)

        val totalCostBd = BigDecimal(safeTotalCostCents)
        val packageCostCents = if (safeQty > BigDecimal.ZERO) {
            totalCostBd.divide(safeQty, 0, RoundingMode.HALF_UP).toLong()
        } else {
            safeTotalCostCents
        }

        val exactCostPerPiece = if (totalPieces > BigDecimal.ZERO) {
            totalCostBd.divide(totalPieces, 6, RoundingMode.HALF_UP)
        } else {
            totalCostBd.divide(safePiecesPerPkg, 6, RoundingMode.HALF_UP)
        }
        val costPerPieceRounded = exactCostPerPiece.setScale(0, RoundingMode.HALF_UP).toLong()

        val sellPriceBd = BigDecimal(safeSellPriceCents)
        val exactProfitPerPiece = sellPriceBd.subtract(exactCostPerPiece)
        val profitPerPieceRounded = exactProfitPerPiece.setScale(0, RoundingMode.HALF_UP).toLong()

        val expectedTotalProfitCents = if (totalPieces > BigDecimal.ZERO) {
            totalPieces.multiply(sellPriceBd)
                .subtract(totalCostBd)
                .setScale(0, RoundingMode.HALF_UP)
                .toLong()
        } else {
            safePiecesPerPkg.multiply(sellPriceBd)
                .subtract(totalCostBd)
                .setScale(0, RoundingMode.HALF_UP)
                .toLong()
        }

        return PackageConversionResult(
            packageQuantity = safeQty,
            piecesPerPackage = safePiecesPerPkg,
            totalPiecesPurchased = totalPieces.stripTrailingZeros(),
            totalSellingUnitsRounded = totalSellingUnitsInt,
            purchasePricePerPackageCents = packageCostCents,
            totalPurchaseCostCents = safeTotalCostCents,
            exactCostPerPieceCents = exactCostPerPiece,
            costPerPieceCentsRounded = costPerPieceRounded,
            sellingPricePerPieceCents = safeSellPriceCents,
            exactProfitPerPieceCents = exactProfitPerPiece,
            profitPerPieceCentsRounded = profitPerPieceRounded,
            expectedTotalProfitCents = expectedTotalProfitCents
        )
    }

    fun calculateFromDecimalStrings(
        packageQtyStr: String,
        piecesPerPackageStr: String,
        purchasePricePerPackageStr: String,
        sellingPricePerPieceStr: String
    ): PackageConversionResult? {
        val qty = packageQtyStr.trim().toBigDecimalOrNull() ?: return null
        val ppp = piecesPerPackageStr.trim().toBigDecimalOrNull() ?: return null
        val pkgCost = purchasePricePerPackageStr.trim().toBigDecimalOrNull() ?: return null
        val sellPrice = sellingPricePerPieceStr.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO
        if (qty <= BigDecimal.ZERO || ppp <= BigDecimal.ZERO || pkgCost < BigDecimal.ZERO) return null
        val pkgCostCents = pkgCost.multiply(HUNDRED).setScale(0, RoundingMode.HALF_UP).toLong()
        val sellCents = sellPrice.multiply(HUNDRED).setScale(0, RoundingMode.HALF_UP).toLong().coerceAtLeast(0L)
        return calculate(qty, ppp, pkgCostCents, sellCents)
    }

    fun calculateFromTotalPurchaseStrings(
        packageQtyStr: String,
        piecesPerPackageStr: String,
        totalPurchasePriceStr: String,
        sellingPricePerPieceStr: String
    ): PackageConversionResult? {
        val qty = packageQtyStr.trim().toBigDecimalOrNull() ?: return null
        val ppp = piecesPerPackageStr.trim().toBigDecimalOrNull() ?: return null
        val totalCost = totalPurchasePriceStr.trim().toBigDecimalOrNull() ?: return null
        val sellPrice = sellingPricePerPieceStr.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO
        if (qty < BigDecimal.ZERO || ppp <= BigDecimal.ZERO || totalCost < BigDecimal.ZERO) return null
        val totalCostCents = totalCost.multiply(HUNDRED).setScale(0, RoundingMode.HALF_UP).toLong()
        val sellCents = sellPrice.multiply(HUNDRED).setScale(0, RoundingMode.HALF_UP).toLong().coerceAtLeast(0L)
        return calculateFromTotalPurchase(qty, ppp, totalCostCents, sellCents)
    }

    fun parseScaledMilli(value: String, defaultMilli: Long = 1000L): Long {
        val bd = value.trim().toBigDecimalOrNull() ?: return defaultMilli
        if (bd <= BigDecimal.ZERO) return defaultMilli
        return bd.multiply(BigDecimal(1000)).setScale(0, RoundingMode.HALF_UP).toLong().coerceAtLeast(1L)
    }

    fun parseDecimalToMilli(value: String): Long? {
        val bd = value.trim().toBigDecimalOrNull() ?: return null
        return bd.multiply(BigDecimal(1000)).setScale(0, RoundingMode.HALF_UP).toLong()
    }

    fun toCompatInt(scaledMilli: Long): Int =
        BigDecimal(scaledMilli).divide(BigDecimal(1000), 0, RoundingMode.HALF_UP).toInt()

    fun formatScaledMilli(scaledMilli: Long): String {
        if (scaledMilli == 0L) return "0"
        val bd = BigDecimal(scaledMilli).divide(BigDecimal(1000), 3, RoundingMode.HALF_UP).stripTrailingZeros()
        return bd.toPlainString()
    }
}

object ContactValidator {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val URL_REGEX = Regex("^https?://[^\\s/$.?#].[^\\s]*$", RegexOption.IGNORE_CASE)

    fun isValidOptionalEmail(value: String): Boolean =
        value.isBlank() || EMAIL_REGEX.matches(value.trim())

    fun isValidOptionalUrl(value: String): Boolean =
        value.isBlank() || URL_REGEX.matches(value.trim())

    fun isValidOptionalPhone(value: String): Boolean {
        val cleaned = value.trim()
        if (cleaned.isEmpty()) return true
        val digits = cleaned.count { it.isDigit() }
        return digits in 7..15
    }

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) trimmed else "https://$trimmed"
    }
}
