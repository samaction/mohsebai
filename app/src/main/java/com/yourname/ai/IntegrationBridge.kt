package com.yourname.ai

/** Contract for future accounting connectors; integrations may only exchange approved events. */
data class IntegrationEvent(val idempotencyKey:String,val eventType:String,val payload:Map<String,String>)
sealed interface IntegrationResult { data object NotConfigured:IntegrationResult; data class Accepted(val externalId:String?):IntegrationResult; data class Rejected(val reason:String):IntegrationResult }
interface ExternalAccountingConnector { suspend fun send(event:IntegrationEvent):IntegrationResult }

/** Safe starting point: no endpoint or credential is embedded in the Android app. */
class RestIntegrationBridge(private val endpoint:String?=null, private val accessTokenProvider:suspend()->String?={null}):ExternalAccountingConnector {
    override suspend fun send(event:IntegrationEvent):IntegrationResult {
        require(event.idempotencyKey.isNotBlank() && event.eventType.isNotBlank()) { "Integration event requires an idempotency key and type" }
        val configured=endpoint?.takeIf { it.startsWith("https://") } ?: return IntegrationResult.NotConfigured
        if(configured.isBlank() || accessTokenProvider()==null) return IntegrationResult.NotConfigured
        // Connector transport is intentionally supplied by a deployment-specific adapter.
        return IntegrationResult.Rejected("No REST transport is configured for $configured")
    }
}
