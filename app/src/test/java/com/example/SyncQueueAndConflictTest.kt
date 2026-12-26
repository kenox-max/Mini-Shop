package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.sync.ConflictDecision
import com.example.core.sync.ConflictResolutionPolicy
import com.example.core.sync.RemoteSnapshotMeta
import com.example.core.sync.SyncQueueRepository
import com.example.core.sync.SyncTransport
import com.example.data.local.MiniShopDatabase
import com.example.data.local.SyncEntityType
import com.example.data.local.SyncErrorCategory
import com.example.data.local.SyncOperationEntity
import com.example.data.local.SyncOperationType
import com.example.data.local.SyncStatus
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SyncQueueAndConflictTest {
    private lateinit var context: Context
    private lateinit var db: MiniShopDatabase
    private var fakeNow = 1_000_000L
    private lateinit var queue: SyncQueueRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MiniShopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        queue = SyncQueueRepository(db.syncDao()) { fakeNow }
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `enqueue deduplicates by operationId and coalesces pending updates`() = runTest {
        val id1 = queue.enqueueOperation(
            businessId = "b1",
            entityType = SyncEntityType.PRODUCT,
            entityId = "p1",
            operationType = SyncOperationType.UPDATE,
            payloadJson = """{"price":100}""",
            operationId = "op-fixed"
        )
        val id2 = queue.enqueueOperation(
            businessId = "b1",
            entityType = SyncEntityType.PRODUCT,
            entityId = "p1",
            operationType = SyncOperationType.UPDATE,
            payloadJson = """{"price":150}""",
            operationId = "op-fixed"
        )
        assertEquals(id1, id2)

        val id3 = queue.enqueueOperation(
            businessId = "b1",
            entityType = SyncEntityType.PRODUCT,
            entityId = "p1",
            operationType = SyncOperationType.UPDATE,
            payloadJson = """{"price":200}""",
            entityVersion = 2L,
            operationId = "op-new"
        )
        assertEquals(id1, id3)

        val all = db.syncDao().getAllOperations()
        assertEquals(1, all.size)
        assertEquals("""{"price":200}""", all.first().payloadJson)
        assertEquals(2L, all.first().entityVersion)
    }

    @Test
    fun `conflict policy protects immutable records and detects newer mutable server versions`() {
        val saleUpdate = SyncOperationEntity(
            operationId = "op-s1",
            entityType = SyncEntityType.SALE,
            entityId = "RCPT-1",
            operationType = SyncOperationType.UPDATE,
            payloadJson = "{}"
        )
        val remoteExisting = RemoteSnapshotMeta(exists = true, version = 1L, lastOperationId = "op-other")
        assertEquals(ConflictDecision.FLAG_CONFLICT, ConflictResolutionPolicy.evaluate(saleUpdate, remoteExisting))

        val saleCreate = saleUpdate.copy(operationType = SyncOperationType.CREATE)
        assertEquals(ConflictDecision.SKIP_IDEMPOTENT_DUPLICATE, ConflictResolutionPolicy.evaluate(saleCreate, remoteExisting))

        val prodUpdate = SyncOperationEntity(
            operationId = "op-p1",
            entityType = SyncEntityType.PRODUCT,
            entityId = "prod-1",
            operationType = SyncOperationType.UPDATE,
            entityVersion = 2L,
            baseUpdatedAtMs = 500L,
            payloadJson = "{}"
        )
        assertEquals(
            ConflictDecision.FLAG_CONFLICT,
            ConflictResolutionPolicy.evaluate(prodUpdate, RemoteSnapshotMeta(exists = true, version = 3L, updatedAtMs = 600L))
        )
        assertEquals(
            ConflictDecision.SKIP_IDEMPOTENT_DUPLICATE,
            ConflictResolutionPolicy.evaluate(prodUpdate, RemoteSnapshotMeta(exists = true, version = 3L, lastOperationId = "op-p1"))
        )
    }

    @Test
    fun `transient network failure backs off and non retryable errors stop immediately`() = runTest {
        queue.enqueueOperation("b1", SyncEntityType.PRODUCT, "p1", SyncOperationType.UPDATE, "{}", operationId = "op-net")
        queue.enqueueOperation("b1", SyncEntityType.PRODUCT, "p2", SyncOperationType.UPDATE, "{}", operationId = "op-perm")
        queue.enqueueOperation("b1", SyncEntityType.PRODUCT, "p3", SyncOperationType.UPDATE, "{}", operationId = "op-auth")

        val transport = object : SyncTransport {
            override suspend fun fetchRemoteMeta(op: SyncOperationEntity) = RemoteSnapshotMeta(exists = false)
            override suspend fun pushOperation(op: SyncOperationEntity, forceOverwrite: Boolean) {
                when (op.operationId) {
                    "op-net" -> throw IOException("offline")
                    "op-perm" -> throw FirebaseFirestoreException("denied", FirebaseFirestoreException.Code.PERMISSION_DENIED)
                    "op-auth" -> throw FirebaseFirestoreException("unauth", FirebaseFirestoreException.Code.UNAUTHENTICATED)
                }
            }
        }

        val report = queue.processPendingOperations(transport)
        assertEquals(3, report.processed)
        assertEquals(1, report.retriedLater)
        assertEquals(1, report.failedPermanent)
        assertEquals(1, report.needsAuth)

        val netOp = db.syncDao().getByOperationId("op-net")!!
        assertEquals(SyncStatus.PENDING, netOp.status)
        assertEquals(1, netOp.retryCount)
        assertTrue(netOp.nextRetryAtMs > fakeNow)
        assertEquals(SyncErrorCategory.TRANSIENT_NETWORK, netOp.errorCategory)

        val permOp = db.syncDao().getByOperationId("op-perm")!!
        assertEquals(SyncStatus.FAILED, permOp.status)
        assertEquals(SyncErrorCategory.PERMISSION_DENIED, permOp.errorCategory)

        val authOp = db.syncDao().getByOperationId("op-auth")!!
        assertEquals(SyncStatus.NEEDS_AUTH, authOp.status)
        assertEquals(SyncErrorCategory.AUTH_REQUIRED, authOp.errorCategory)

        // Manual retry resets FAILED and NEEDS_AUTH back to PENDING
        val resetCount = queue.retryAllFailed()
        assertEquals(2, resetCount)
    }

    @Test
    fun `conflict resolution supports keep local and accept server workflows`() = runTest {
        val opKeepId = queue.enqueueOperation("b1", SyncEntityType.PRODUCT, "p1", SyncOperationType.UPDATE, """{"name":"Local"}""", entityVersion = 1L, baseUpdatedAtMs = 100L)
        val opAcceptId = queue.enqueueOperation("b1", SyncEntityType.PRODUCT, "p2", SyncOperationType.UPDATE, """{"name":"Local2"}""", entityVersion = 1L, baseUpdatedAtMs = 100L)

        var pushedForce = false
        val conflictTransport = object : SyncTransport {
            override suspend fun fetchRemoteMeta(op: SyncOperationEntity) =
                RemoteSnapshotMeta(exists = true, version = 5L, updatedAtMs = 999L, snapshotJson = """{"name":"Server"}""")
            override suspend fun pushOperation(op: SyncOperationEntity, forceOverwrite: Boolean) {
                if (forceOverwrite) pushedForce = true
            }
        }

        val drain = queue.processPendingOperations(conflictTransport)
        assertEquals(2, drain.conflicts)
        assertEquals(2, queue.observeStatusSummary().first().conflictCount)

        queue.resolveConflictKeepLocal(opKeepId, conflictTransport).getOrThrow()
        assertTrue(pushedForce)
        assertEquals(SyncStatus.SYNCED, db.syncDao().getOperationById(opKeepId)!!.status)

        var appliedServerJson = ""
        queue.resolveConflictAcceptServer(opAcceptId) { _, _, serverJson ->
            appliedServerJson = serverJson
        }.getOrThrow()
        assertEquals("""{"name":"Server"}""", appliedServerJson)
        assertEquals(SyncStatus.SYNCED, db.syncDao().getOperationById(opAcceptId)!!.status)
    }
}
