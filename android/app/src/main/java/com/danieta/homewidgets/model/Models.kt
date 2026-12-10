package com.danieta.homewidgets.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable data class CollectionRule(val kind: String, val operator: String, val value: String)
@Serializable data class CollectionItem(val entityId: String, val position: Int, val source: String = "explicit", val overrides: Map<String, JsonElement> = emptyMap())
@Serializable data class CollectionSection(
    val id: String,
    val name: String,
    val position: Int,
    val visible: Boolean = true,
    val showTitle: Boolean? = null,
    val icon: String? = null,
    val collectionId: String? = null,
    val rules: List<CollectionRule> = emptyList(),
    val items: List<CollectionItem> = emptyList(),
    val appearance: Map<String, JsonElement> = emptyMap(),
    val entityGroups: Map<String, List<String>> = emptyMap(),
)
@Serializable data class CollectionDocument(
    val id: String, val homeId: String, val name: String, val visibility: String,
    val revision: Long, val rules: List<CollectionRule> = emptyList(),
    val items: List<CollectionItem> = emptyList(), val appearance: Map<String, JsonElement> = emptyMap(),
    val entityGroups: Map<String, List<String>> = emptyMap(),
    val type: String = "simple", val sections: List<CollectionSection> = emptyList(),
)
@Serializable data class CollectionList(val items: List<CollectionDocument>)
@Serializable data class HomeSummary(val id: String, val name: String, val revision: Long, val role: String)
@Serializable data class HomeList(val items: List<HomeSummary>)
@Serializable data class PairingRequest(val code: String, val installationId: String)
@Serializable data class SessionResponse(val accessToken: String, val refreshToken: String, val expiresIn: Long, val homeId: String)
@Serializable data class RefreshRequest(val refreshToken: String)
@Serializable data class AccessTokenResponse(val accessToken: String, val expiresIn: Long)
@Serializable data class DeviceRegistration(val installationId: String, val platform: String = "android", val appVersion: String, val protocolVersion: String, val name: String)
@Serializable data class DeviceResponse(val id: String)
@Serializable data class PushTokenRequest(val token: String)
@Serializable data class HaTokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("token_type") val tokenType: String,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresIn: Long,
)
@Serializable data class HaState(
    @SerialName("entity_id") val entityId: String,
    val state: String,
    val attributes: Map<String, JsonElement>,
    @SerialName("last_updated") val lastUpdated: String,
)
@Serializable data class ReleaseInfo(
    @SerialName("version_name") val versionName: String,
    @SerialName("version_code") val versionCode: Int,
    val channel: String,
    val sha256: String,
    @SerialName("size_bytes") val sizeBytes: Long,
    val changelog: String,
    @SerialName("published_at") val publishedAt: Long,
)

