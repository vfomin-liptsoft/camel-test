package org.example

import org.apache.camel.AggregationStrategy
import org.apache.camel.Exchange
import org.example.model.Account
import org.example.model.AggregatedResponse
import org.example.model.PayrollResponse
import org.example.model.TariffResponse
import org.slf4j.LoggerFactory

class DataAggregationStrategy : AggregationStrategy {

    private val logger = LoggerFactory.getLogger(DataAggregationStrategy::class.java)

    override fun aggregate(oldExchange: Exchange?, newExchange: Exchange): Exchange {
        val newBody = newExchange.getIn().body

        logger.debug(
            "Aggregating: old={}, new={}",
            oldExchange?.getIn()?.body?.javaClass?.simpleName ?: "null",
            newBody?.javaClass?.simpleName
        )

        // Get or create aggregated response
        val aggregatedData = if (oldExchange == null) {
            createInitialAggregation(newBody, newExchange)
        } else {
            oldExchange.getIn().getBody(AggregatedResponse::class.java)
                ?: run {
                    logger.warn("Expected AggregatedResponse but got: {}", oldExchange.getIn().body?.javaClass)
                    createFallbackAggregation(newExchange)
                }
        }

        val updatedData = mergeData(aggregatedData, newBody)

        val resultExchange = oldExchange ?: newExchange
        resultExchange.getIn().body = updatedData

        mergeHeaders(newExchange, resultExchange)

        return resultExchange
    }

    private fun createInitialAggregation(body: Any?, exchange: Exchange): AggregatedResponse {
        val userId = extractUserId(body, exchange)

        return when (body) {
            is AggregatedResponse -> body
            is Account -> AggregatedResponse(userId = userId, accountData = body)
            is TariffResponse -> AggregatedResponse(userId = userId, restData = body)
            is PayrollResponse -> AggregatedResponse(userId = userId, soapData = body)
            else -> {
                logger.warn("Unknown body type in first exchange: {}", body?.javaClass)
                AggregatedResponse(userId = userId)
            }
        }
    }

    private fun createFallbackAggregation(exchange: Exchange): AggregatedResponse {
        val userId = exchange.getIn().getHeader("userId", String::class.java)?.toLongOrNull() ?: -1L
        return AggregatedResponse(userId = userId)
    }

    private fun mergeData(aggregated: AggregatedResponse, newBody: Any?): AggregatedResponse {
        return when (newBody) {
            is Account -> aggregated.copy(accountData = newBody)
            is TariffResponse -> aggregated.copy(restData = newBody)
            is PayrollResponse -> aggregated.copy(soapData = newBody)
            is AggregatedResponse -> aggregated.copy(
                accountData = newBody.accountData ?: aggregated.accountData,
                restData = newBody.restData ?: aggregated.restData,
                soapData = newBody.soapData ?: aggregated.soapData
            )

            else -> {
                logger.warn("Unknown class: {}", newBody?.javaClass)
                aggregated
            }
        }
    }

    private fun extractUserId(body: Any?, exchange: Exchange): Long {
        return when (body) {
            is Account -> body.userId ?: -1L
            is TariffResponse -> body.userId
            is PayrollResponse -> body.userId
            is AggregatedResponse -> body.userId
            else -> exchange.getIn().getHeader("userId", String::class.java)?.toLongOrNull() ?: -1L
        }
    }

    private fun mergeHeaders(source: Exchange, target: Exchange) {
        source.getIn().headers.forEach { (key, value) ->
            if (!target.getIn().headers.containsKey(key)) {
                target.getIn().setHeader(key, value)
            }
        }
    }
}