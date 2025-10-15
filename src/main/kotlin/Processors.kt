package org.example

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.xml.XmlMapper
import org.apache.camel.Exchange
import org.apache.camel.Processor
import org.example.model.*
import java.time.LocalDateTime
import java.util.*

class AccountDataProcessor : Processor {
    override fun process(exchange: Exchange) {
        val result = exchange.getIn().body as? Map<*, *>
        if (result != null && result.isNotEmpty()) {
            val accountData = Account(
                id = result["ID"]?.toString()?.toLong(),
                userId = result["USER_ID"]?.toString()?.toLong(),
                accountNumber = result["ACCOUNT_NUMBER"]?.toString(),
                amount = result["AMOUNT"]?.toString()?.toBigDecimal(),
                currency = result["CURRENCY"]?.toString()
            )
            exchange.getIn().body = accountData
        } else {
            exchange.getIn().body = null
        }
    }
}

class SoapRequestProcessor(private val xmlMapper: XmlMapper) : Processor {
    override fun process(exchange: Exchange) {
        val userId = exchange.getIn().getHeader("userId", String::class.java)?.toLong() ?: 0L

        val request = PayrollRequest(userId = userId)
        val soapBody = SimpleSoapBody(payrollRequest = request)
        val envelope = SimpleSoapEnvelope(body = soapBody)

        val xmlRequest = xmlMapper.writeValueAsString(envelope)

        exchange.getIn().body = xmlRequest
        exchange.getIn().setHeader(Exchange.CONTENT_TYPE, "text/xml")
    }
}

class SoapResponseProcessor(private val xmlMapper: XmlMapper) : Processor {
    override fun process(exchange: Exchange) {
        val xmlResponse = exchange.getIn().getBody(String::class.java)

        val envelope = xmlMapper.readValue(xmlResponse, SimpleSoapEnvelope::class.java)
        val payrollResponse = envelope.body.payrollResponse

        exchange.getIn().body = payrollResponse
    }
}

class KafkaEventProcessor(private val objectMapper: ObjectMapper) : Processor {
    override fun process(exchange: Exchange) {
        val aggregatedData = exchange.getIn().getBody(AggregatedResponse::class.java)
        val userId = exchange.getIn().getHeader("userId", String::class.java)

        val kafkaEvent = KafkaEvent(
            eventId = UUID.randomUUID().toString(),
            userId = userId ?: "",
            data = mapOf(
                "userId" to userId,
                "hasAccountData" to (aggregatedData?.accountData != null),
                "hasRestData" to (aggregatedData?.restData != null),
                "hasSoapData" to (aggregatedData?.soapData != null),
                "processedAt" to LocalDateTime.now().toString()
            )
        )

        val jsonEvent = objectMapper.writeValueAsString(kafkaEvent)
        exchange.getIn().body = jsonEvent
        exchange.getIn().setHeader("kafka.KEY", userId)
    }
}