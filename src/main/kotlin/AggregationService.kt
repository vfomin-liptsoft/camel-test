package org.example

import com.fasterxml.jackson.databind.ObjectMapper
import org.apache.camel.ProducerTemplate
import org.slf4j.LoggerFactory
import java.util.*

class AggregationService(
    private val producerTemplate: ProducerTemplate,
    private val objectMapper: ObjectMapper
) {
    private val logger = LoggerFactory.getLogger(AggregationService::class.java)

    fun aggregateData(userId: String): String {
        val actualRequestId = UUID.randomUUID().toString()

        logger.info("Starting aggregation process for userId: $userId, requestId: $actualRequestId")

        val headers = mapOf(
            "userId" to userId,
            "requestId" to actualRequestId
        )

        return try {
            // Send message to Camel route and wait for response
            val result = producerTemplate.requestBodyAndHeaders(
                "direct:aggregate",
                null,
                headers,
                String::class.java
            )

            logger.info("Aggregation completed successfully for requestId: $actualRequestId")
            result
        } catch (e: Exception) {
            logger.error("Error during aggregation for requestId: $actualRequestId", e)

            // Return error response
            val errorResponse = mapOf(
                "error" to true,
                "message" to (e.message ?: "Unknown error occurred"),
                "requestId" to actualRequestId,
                "userId" to userId
            )
            objectMapper.writeValueAsString(errorResponse)
        }
    }
}