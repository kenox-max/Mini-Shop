package com.example.core.backup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class DriveAuthException(message: String) : IOException(message)
class DriveTransientException(message: String) : IOException(message)

data class DriveBackupFileMeta(
    val id: String,
    val name: String,
    val modifiedTimeMs: Long,
    val sizeBytes: Long,
    val shopName: String = "",
    val recordCount: Int = 0
)

@Serializable
private data class DriveFileListResponse(
    val files: List<DriveFileResourceDto> = emptyList()
)

@Serializable
private data class DriveFileResourceDto(
    val id: String = "",
    val name: String = "",
    val modifiedTime: String = "",
    val size: String = "0",
    val appProperties: Map<String, String> = emptyMap()
)

@Serializable
private data class DriveUploadMetadataDto(
    val name: String,
    val parents: List<String>,
    val mimeType: String,
    val appProperties: Map<String, String> = emptyMap()
)

class GoogleDriveBackupClient(
    private val httpClient: OkHttpClient = defaultOkHttpClient(),
    private val baseApiUrl: String = DEFAULT_DRIVE_API_URL,
    private val baseUploadUrl: String = DEFAULT_DRIVE_UPLOAD_URL
) {
    companion object {
        const val DEFAULT_DRIVE_API_URL = "https://www.googleapis.com/drive/v3"
        const val DEFAULT_DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3"
        const val AUTO_BACKUP_PREFIX = "fenshop_auto_"
        const val BACKUP_EXTENSION = ".msbak"
        const val MAX_DOWNLOAD_BYTES = 25L * 1024L * 1024L

        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
            .build()

        internal fun parseRfc3339Millis(value: String): Long {
            if (value.isBlank()) return 0L
            val patterns = listOf(
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ss'Z'"
            )
            for (pattern in patterns) {
                val parsed = runCatching {
                    SimpleDateFormat(pattern, Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }.parse(value)?.time
                }.getOrNull()
                if (parsed != null) return parsed
            }
            return 0L
        }
    }

    suspend fun listBackups(accessToken: String): List<DriveBackupFileMeta> = withContext(Dispatchers.IO) {
        val url = "$baseApiUrl/files" +
            "?spaces=appDataFolder" +
            "&q=trashed%3Dfalse" +
            "&fields=files(id,name,modifiedTime,size,appProperties)" +
            "&orderBy=modifiedTime%20desc" +
            "&pageSize=20"
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        executeForString(request) { body ->
            val parsed = json.decodeFromString<DriveFileListResponse>(body)
            parsed.files
                .filter { it.id.isNotBlank() && it.name.endsWith(BACKUP_EXTENSION, ignoreCase = true) }
                .map { it.toMeta() }
        }
    }

    suspend fun uploadAutoBackup(
        accessToken: String,
        fileName: String,
        encryptedEnvelopeJson: String,
        shopName: String,
        recordCount: Int
    ): DriveBackupFileMeta = withContext(Dispatchers.IO) {
        val metadata = DriveUploadMetadataDto(
            name = fileName,
            parents = listOf("appDataFolder"),
            mimeType = "application/octet-stream",
            appProperties = mapOf(
                "shopName" to shopName.take(100),
                "recordCount" to recordCount.toString(),
                "app" to "FenShop"
            )
        )
        val metadataJson = json.encodeToString(metadata)
        val body = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(metadataJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .addPart(encryptedEnvelopeJson.toRequestBody("application/octet-stream".toMediaType()))
            .build()

        val url = "$baseUploadUrl/files?uploadType=multipart&fields=id,name,modifiedTime,size,appProperties"
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .post(body)
            .build()

        executeForString(request) { respBody ->
            json.decodeFromString<DriveFileResourceDto>(respBody).toMeta()
        }
    }

    suspend fun downloadBackup(accessToken: String, fileId: String): String = withContext(Dispatchers.IO) {
        require(fileId.isNotBlank()) { "Drive file ID is required" }
        val encodedId = URLEncoder.encode(fileId, "UTF-8")
        val url = "$baseApiUrl/files/$encodedId?alt=media"
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        executeForString(request) { body ->
            require(body.length <= MAX_DOWNLOAD_BYTES) { "Backup file exceeds maximum allowed size" }
            body
        }
    }

    suspend fun pruneOldAutoBackups(accessToken: String, keepCount: Int = 3) {
        val all = listBackups(accessToken)
            .filter { it.name.startsWith(AUTO_BACKUP_PREFIX) }
            .sortedByDescending { it.modifiedTimeMs }
        if (all.size <= keepCount) return
        withContext(Dispatchers.IO) {
            all.drop(keepCount).forEach { obsolete ->
                runCatching {
                    val encodedId = URLEncoder.encode(obsolete.id, "UTF-8")
                    val req = Request.Builder()
                        .url("$baseApiUrl/files/$encodedId")
                        .header("Authorization", "Bearer $accessToken")
                        .delete()
                        .build()
                    httpClient.newCall(req).execute().close()
                }
            }
        }
    }

    private inline fun <T> executeForString(request: Request, mapper: (String) -> T): T {
        val response = try {
            httpClient.newCall(request).execute()
        } catch (io: IOException) {
            throw DriveTransientException(io.localizedMessage ?: "Network unavailable")
        }
        return response.use { resp ->
            val code = resp.code
            val bodyStr = resp.body?.string().orEmpty()
            when {
                code in 200..299 -> mapper(bodyStr)
                code == 401 || code == 403 -> throw DriveAuthException("Google Drive permission expired or denied ($code)")
                code == 429 || code >= 500 -> throw DriveTransientException("Google Drive temporarily unavailable ($code)")
                else -> throw IOException("Google Drive request failed ($code)")
            }
        }
    }

    private fun DriveFileResourceDto.toMeta(): DriveBackupFileMeta = DriveBackupFileMeta(
        id = id,
        name = name,
        modifiedTimeMs = parseRfc3339Millis(modifiedTime),
        sizeBytes = size.toLongOrNull() ?: 0L,
        shopName = appProperties["shopName"].orEmpty(),
        recordCount = appProperties["recordCount"]?.toIntOrNull() ?: 0
    )
}
