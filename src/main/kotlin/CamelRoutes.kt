package org.example

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializationFeature
import com.fasterxml.jackson.dataformat.xml.JacksonXmlModule
import com.fasterxml.jackson.dataformat.xml.XmlMapper
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import org.apache.camel.Exchange
import org.apache.camel.builder.RouteBuilder
import org.apache.camel.model.dataformat.JsonLibrary
import org.example.model.AggregatedResponse
import org.example.model.TariffResponse

class MainAggregationRoute(
    private val config: AppConfiguration,
    private val objectMapper: ObjectMapper
) : RouteBuilder() {

    val xmlMapper = XmlMapper.builder()
        .addModule(JacksonXmlModule())
        .addModule(JavaTimeModule())
        .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
        .configure(DeserializationFeature.ACCEPT_EMPTY_STRING_AS_NULL_OBJECT, true)
        .configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false)
        .configure(SerializationFeature.INDENT_OUTPUT, true)
        .build()
        .apply {
            registerKotlinModule()
        }

    override fun configure() {
        // Error handler
        errorHandler(
            defaultErrorHandler()
                .maximumRedeliveries(3)
                .redeliveryDelay(1000)
                .logExhausted(true)
                .logStackTrace(true)
        )

        // Exception handling
        onException(Exception::class.java)
            .handled(true)
            .log("Error occurred: \${exception.message}")
            .process { exchange ->
                val error = mapOf(
                    "error" to true,
                    "message" to exchange.getProperty(Exchange.EXCEPTION_CAUGHT, Exception::class.java).message,
                    "requestId" to exchange.getIn().getHeader("requestId")
                )
                exchange.getIn().body = objectMapper.writeValueAsString(error)
            }
            .end()

        // Main aggregation route
        from("direct:aggregate")
            .routeId("main-aggregation-route")
            .log("Starting aggregation for requestId: \${header.requestId}")

            // Multicast to fetch data from all sources in parallel
            .multicast()
            .parallelProcessing()
            .aggregationStrategy(DataAggregationStrategy())
            .to(
                "direct:fetchAccountData",
                "direct:fetchRestData",
                "direct:fetchSoapData"
            )
            .end()

            // Send event to Kafka asynchronously
            .wireTap("direct:sendToKafka")

            // Convert result to JSON
            .process { exchange ->
                val result = exchange.getIn().getBody(AggregatedResponse::class.java)
                exchange.getIn().body = objectMapper.writeValueAsString(result)
            }

            .log("Aggregation completed for requestId: \${header.requestId}")
            .end()

        // Route to fetch account data from second view
        from("direct:fetchAccountData")
            .routeId("fetch-account-data")
            .log("Fetching account data for userId: \${header.userId}")
            .setBody(simple("\${header.userId}"))
            .to("sql:SELECT * FROM ibs.etl_test_accounts WHERE user_id = :#\${body}?dataSource=#dataSource&outputType=SelectOne")
            .process(AccountDataProcessor())
            .end()

        // Route to fetch data from REST service
        from("direct:fetchRestData")
            .routeId("fetch-rest-data")
            .log("Calling REST service for userId: \${header.userId}")
            .setHeader(Exchange.HTTP_METHOD, constant("GET"))
            .setHeader(Exchange.CONTENT_TYPE, constant("application/json"))
            .setHeader("userId", simple("\${header.userId}"))
            .recipientList(simple("${config.services.restUrl}/rest/\${header.userId}?bridgeEndpoint=true"))
            .unmarshal().json(JsonLibrary.Jackson, TariffResponse::class.java)
            .end()

        // Route to fetch data from SOAP service
        from("direct:fetchSoapData")
            .routeId("fetch-soap-data")
            .log("Calling SOAP service for userId: \${header.userId}")
            .process(SoapRequestProcessor(xmlMapper))
            .setHeader(Exchange.HTTP_METHOD, constant("POST"))
            .setHeader(Exchange.CONTENT_TYPE, constant("text/xml"))
            .to("${config.services.soapUrl}/soap?bridgeEndpoint=true")
            .process(SoapResponseProcessor(xmlMapper))
            .end()

        // Route to send event to Kafka
        from("direct:sendToKafka")
            .routeId("send-to-kafka")
            .log("Sending event to Kafka for requestId: \${header.requestId}")
            .process(KafkaEventProcessor(objectMapper))
            .to("kafka:${config.kafka.topic}")
            .log("Event sent to Kafka successfully")
            .end()
    }
}
