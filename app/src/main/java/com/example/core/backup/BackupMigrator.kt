package com.example.core.backup

import com.example.data.local.MiniShopBackupPayload
import com.example.data.local.MiniShopDatabase
import com.example.data.local.SyncErrorCategory
import com.example.data.local.SyncStatus

class UnsupportedBackupVersionException(message: String) : IllegalArgumentException(message)

data class BackupMigrationResult(
    val payload: MiniShopBackupPayload,
    val sourceFormatVersion: Int,
    val sourceSchemaVersion: Int,
    val appliedSteps: List<String>
)

/**
 * Decouples backup archive format versions from Room database schema versions.
 * Safely migrates older v1/v2/v3 backups forward to v4 while rejecting unsupported versions.
 */
object BackupMigrator {
    const val MIN_SUPPORTED_FORMAT_VERSION = 1
    const val CURRENT_FORMAT_VERSION = 4

    fun migrate(raw: MiniShopBackupPayload): BackupMigrationResult {
        val sourceFormat = raw.formatVersion
        val sourceSchema = raw.schemaVersion

        if (sourceFormat < MIN_SUPPORTED_FORMAT_VERSION) {
            throw UnsupportedBackupVersionException(
                "Invalid backup format version ($sourceFormat). Expected $MIN_SUPPORTED_FORMAT_VERSION..$CURRENT_FORMAT_VERSION."
            )
        }
        if (sourceFormat > CURRENT_FORMAT_VERSION) {
            throw UnsupportedBackupVersionException(
                "This backup uses a newer format (v$sourceFormat) than this app supports (v$CURRENT_FORMAT_VERSION). Please update Fen Shop before restoring."
            )
        }

        val steps = mutableListOf<String>()
        var current = raw

        if (current.formatVersion < 2) {
            current = migrateV1ToV2(current)
            steps.add("v1->v2: normalized integer quantities to milli-units")
        }
        if (current.formatVersion < 3) {
            current = migrateV2ToV3(current)
            steps.add("v2->v3: normalized sale item pricing/cost snapshots and statuses")
        }
        if (current.formatVersion < 4) {
            current = migrateV3ToV4(current)
            steps.add("v3->v4: decoupled formatVersion and backfilled defaults for extended tables")
        }

        // Always normalize legacy fields safely even if a v4 file came from an older schema snapshot
        current = ensureNormalizedQuantitiesAndIntegrity(current)

        return BackupMigrationResult(
            payload = current.copy(
                formatVersion = CURRENT_FORMAT_VERSION,
                schemaVersion = MiniShopDatabase.CURRENT_SCHEMA_VERSION
            ),
            sourceFormatVersion = sourceFormat,
            sourceSchemaVersion = sourceSchema,
            appliedSteps = steps
        )
    }

    private fun migrateV1ToV2(payload: MiniShopBackupPayload): MiniShopBackupPayload {
        return ensureNormalizedQuantitiesAndIntegrity(payload).copy(formatVersion = 2)
    }

    private fun migrateV2ToV3(payload: MiniShopBackupPayload): MiniShopBackupPayload {
        val normalizedSaleItems = payload.saleItems.map { si ->
            si.copy(
                standardUnitPriceCentsSnapshot = if (si.standardUnitPriceCentsSnapshot == 0L && si.unitPriceCentsSnapshot > 0L) {
                    si.unitPriceCentsSnapshot
                } else {
                    si.standardUnitPriceCentsSnapshot
                },
                lineCostCents = if (si.lineCostCents == 0L && si.costCalculable && si.unitCostCentsSnapshot > 0L && si.quantity > 0) {
                    si.unitCostCentsSnapshot * si.quantity
                } else {
                    si.lineCostCents
                }
            )
        }
        val normalizedUsers = payload.shopUsers.map { u ->
            u.copy(status = u.status.ifBlank { if (u.isActive) "ACTIVE" else "DEACTIVATED" })
        }
        return payload.copy(
            formatVersion = 3,
            saleItems = normalizedSaleItems,
            shopUsers = normalizedUsers
        )
    }

    private fun migrateV3ToV4(payload: MiniShopBackupPayload): MiniShopBackupPayload {
        val validAiConvIds = payload.aiConversations.map { it.id }.toSet()
        val safeAiMessages = payload.aiMessages.filter { it.conversationId in validAiConvIds }
        val normalizedSyncOps = payload.syncOperations.map { op ->
            op.copy(
                status = op.status.ifBlank { SyncStatus.PENDING },
                errorCategory = op.errorCategory.ifBlank { SyncErrorCategory.NONE }
            )
        }
        return payload.copy(
            formatVersion = 4,
            aiMessages = safeAiMessages,
            syncOperations = normalizedSyncOps
        )
    }

    private fun ensureNormalizedQuantitiesAndIntegrity(payload: MiniShopBackupPayload): MiniShopBackupPayload {
        val normalizedProducts = payload.products.map { p ->
            if (p.stockQtyMilli == 0L && p.stockQty != 0) {
                p.copy(stockQtyMilli = p.stockQty.toLong() * 1000L)
            } else {
                p
            }
        }
        val normalizedLots = payload.inventoryLots.map { l ->
            l.copy(
                originalQtyMilli = if (l.originalQtyMilli == 0L && l.originalQtyUnits != 0) {
                    l.originalQtyUnits.toLong() * 1000L
                } else {
                    l.originalQtyMilli
                },
                remainingQtyMilli = if (l.remainingQtyMilli == 0L && l.remainingQtyUnits != 0) {
                    l.remainingQtyUnits.toLong() * 1000L
                } else {
                    l.remainingQtyMilli
                }
            )
        }
        val normalizedSaleItems = payload.saleItems.map { si ->
            si.copy(
                quantityMilli = if (si.quantityMilli == 0L && si.quantity != 0 && si.isQuantityKnown) {
                    si.quantity.toLong() * 1000L
                } else {
                    si.quantityMilli
                },
                standardUnitPriceCentsSnapshot = if (si.standardUnitPriceCentsSnapshot == 0L && si.unitPriceCentsSnapshot > 0L) {
                    si.unitPriceCentsSnapshot
                } else {
                    si.standardUnitPriceCentsSnapshot
                },
                lineCostCents = if (si.lineCostCents == 0L && si.costCalculable && si.unitCostCentsSnapshot > 0L && si.quantity > 0) {
                    si.unitCostCentsSnapshot * si.quantity
                } else {
                    si.lineCostCents
                }
            )
        }
        val normalizedMovements = payload.stockMovements.map { m ->
            m.copy(
                deltaQtyMilli = if (m.deltaQtyMilli == 0L && m.deltaQty != 0) {
                    m.deltaQty.toLong() * 1000L
                } else {
                    m.deltaQtyMilli
                },
                balanceAfterMilli = if (m.balanceAfterMilli == 0L && m.balanceAfter != 0) {
                    m.balanceAfter.toLong() * 1000L
                } else {
                    m.balanceAfterMilli
                }
            )
        }
        return payload.copy(
            products = normalizedProducts,
            inventoryLots = normalizedLots,
            saleItems = normalizedSaleItems,
            stockMovements = normalizedMovements
        )
    }
}
