package org.example.model

data class KafkaEvent(
    val eventId: String,
    val userId: String,
    val data: Map<String, Any?>
)