package com.example.data.catalog

import com.example.shared.catalog.CatalogCacheMetadata
import com.example.shared.catalog.LoveCatalogJson
import com.example.shared.catalog.LoveCatalogMerger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit

sealed interface RemoteCatalogFetchResult {
    data class Success(
        val rawJson: String,
        val metadata: CatalogCacheMetadata,
    ) : RemoteCatalogFetchResult

    data object NotModified : RemoteCatalogFetchResult

    data class Failure(
        val error: Throwable,
    ) : RemoteCatalogFetchResult
}

/**
 * Gateway for fetching dynamic remote catalog updates from an HTTPS JSON pack or Firestore.
 *
 * Enforces strict security & privacy invariants:
 * - HTTPS only (rejects http://, file://, private IPv4/IPv6, and localhost).
 * - Maximum payload size: 2 MB.
 * - Silent fallback on network/server errors without crashing.
 */
open class RemoteCatalogSyncGateway(
    private val httpClient: OkHttpClient = createDefaultHttpClient(),
    private val firestoreProvider: () -> com.google.firebase.firestore.FirebaseFirestore? = {
        runCatching {
            val apps = com.google.firebase.FirebaseApp.getApps(
                com.google.firebase.FirebaseApp.getInstance().applicationContext
            )
            if (apps.isNotEmpty()) com.google.firebase.firestore.FirebaseFirestore.getInstance() else null
        }.getOrNull()
    },
    private val isOnlineProvider: () -> Boolean = { true },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {

    open suspend fun fetchLatest(
        customUrl: String? = null,
        currentMetadata: CatalogCacheMetadata? = null,
    ): RemoteCatalogFetchResult = withContext(ioDispatcher) {
        if (!isOnlineProvider()) {
            return@withContext RemoteCatalogFetchResult.Failure(IOException("Device is offline"))
        }

        val trimmedUrl = customUrl?.trim()?.takeIf { it.isNotEmpty() }
        if (trimmedUrl != null) {
            fetchFromHttps(trimmedUrl, currentMetadata?.remoteEtag)
        } else {
            val firestoreResult = fetchFromFirestore()
            if (firestoreResult is RemoteCatalogFetchResult.Success || firestoreResult is RemoteCatalogFetchResult.NotModified) {
                firestoreResult
            } else {
                firestoreResult
            }
        }
    }

    open suspend fun fetchFromHttps(
        url: String,
        currentEtag: String? = null,
    ): RemoteCatalogFetchResult = withContext(ioDispatcher) {
        val validationError = validateHttpsUrl(url)
        if (validationError != null) {
            return@withContext RemoteCatalogFetchResult.Failure(IllegalArgumentException(validationError))
        }

        try {
            val requestBuilder = Request.Builder()
                .url(url)
                .get()

            if (!currentEtag.isNullOrBlank()) {
                requestBuilder.header("If-None-Match", currentEtag.trim())
            }

            httpClient.newCall(requestBuilder.build()).execute().use { response ->
                if (response.code == 304) {
                    return@withContext RemoteCatalogFetchResult.NotModified
                }

                if (!response.isSuccessful) {
                    return@withContext RemoteCatalogFetchResult.Failure(
                        IOException("HTTP ${response.code} ${response.message}")
                    )
                }

                val body = response.body ?: return@withContext RemoteCatalogFetchResult.Failure(
                    IOException("Response body is empty")
                )

                val contentLength = body.contentLength()
                if (contentLength > MAX_RESPONSE_BYTES) {
                    return@withContext RemoteCatalogFetchResult.Failure(
                        IOException("Catalog response exceeds 2MB limit: $contentLength bytes")
                    )
                }

                val rawJson = body.string()
                if (rawJson.length > MAX_RESPONSE_BYTES) {
                    return@withContext RemoteCatalogFetchResult.Failure(
                        IOException("Catalog payload exceeds 2MB limit: ${rawJson.length} chars")
                    )
                }

                val decoded = LoveCatalogJson.decodeDocumentOrNull(rawJson)
                    ?: return@withContext RemoteCatalogFetchResult.Failure(
                        IllegalArgumentException("Invalid JSON format for LoveCatalogDocument")
                    )

                val validation = LoveCatalogMerger.validateDocument(decoded)
                if (!validation.isValid) {
                    return@withContext RemoteCatalogFetchResult.Failure(
                        IllegalArgumentException("Catalog validation failed: ${validation.errors.joinToString("; ")}")
                    )
                }

                val etag = response.header("ETag")?.trim()
                val metadata = CatalogCacheMetadata(
                    remoteVersion = decoded.catalogVersion,
                    remoteEtag = etag,
                    remoteSourceUrl = url,
                    lastFetchedAtEpochMs = clock(),
                )

                RemoteCatalogFetchResult.Success(rawJson, metadata)
            }
        } catch (e: Exception) {
            RemoteCatalogFetchResult.Failure(e)
        }
    }

    open suspend fun fetchFromFirestore(
        docPath: String = DEFAULT_FIRESTORE_PATH,
    ): RemoteCatalogFetchResult = withContext(ioDispatcher) {
        try {
            val firestore = firestoreProvider()
                ?: return@withContext RemoteCatalogFetchResult.Failure(
                    IllegalStateException("Firestore is not available")
                )

            val snapshot = firestore.document(docPath).get().await()
            if (!snapshot.exists()) {
                return@withContext RemoteCatalogFetchResult.Failure(
                    IOException("Firestore dynamic catalog document not found at $docPath")
                )
            }

            val rawJson = snapshot.getString("payloadJson")
                ?: snapshot.getString("catalogJson")
                ?: return@withContext RemoteCatalogFetchResult.Failure(
                    IOException("Missing payloadJson field in dynamic catalog document")
                )

            val decoded = LoveCatalogJson.decodeDocumentOrNull(rawJson)
                ?: return@withContext RemoteCatalogFetchResult.Failure(
                    IllegalArgumentException("Failed to decode catalog payload from Firestore")
                )

            val validation = LoveCatalogMerger.validateDocument(decoded)
            if (!validation.isValid) {
                return@withContext RemoteCatalogFetchResult.Failure(
                    IllegalArgumentException("Firestore catalog validation failed: ${validation.errors.joinToString("; ")}")
                )
            }

            val version = snapshot.getString("catalogVersion") ?: decoded.catalogVersion
            val etag = snapshot.getString("etag") ?: snapshot.get("updatedAt")?.toString()
            val metadata = CatalogCacheMetadata(
                remoteVersion = version,
                remoteEtag = etag,
                remoteSourceUrl = "firestore://$docPath",
                lastFetchedAtEpochMs = clock(),
            )

            RemoteCatalogFetchResult.Success(rawJson, metadata)
        } catch (e: Exception) {
            RemoteCatalogFetchResult.Failure(e)
        }
    }

    private fun validateHttpsUrl(rawUrl: String): String? {
        val uri = runCatching { URI.create(rawUrl) }.getOrNull()
            ?: return "Malformed URL"

        val scheme = uri.scheme?.lowercase()
        if (scheme != "https") {
            return "Insecure scheme '$scheme'; only HTTPS is supported"
        }

        val host = uri.host?.lowercase() ?: return "Missing host"
        if (host == "localhost" ||
            host == "127.0.0.1" ||
            host == "::1" ||
            host.startsWith("10.") ||
            host.startsWith("192.168.") ||
            host.matches(Regex("^172\\.(1[6-9]|2[0-9]|3[0-1])\\..*")) ||
            host.endsWith(".local") ||
            host.endsWith(".internal")
        ) {
            return "Private/internal hostnames are forbidden"
        }

        return null
    }

    companion object {
        const val DEFAULT_FIRESTORE_PATH = "dynamic_catalog/current"
        const val MAX_RESPONSE_BYTES: Long = 2 * 1024 * 1024L // 2 MB

        fun createDefaultHttpClient(): OkHttpClient =
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .followRedirects(false)
                .followSslRedirects(false)
                .build()
    }
}
