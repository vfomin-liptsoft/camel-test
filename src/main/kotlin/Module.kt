package org.example

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializationFeature
import com.fasterxml.jackson.dataformat.xml.JacksonXmlModule
import com.fasterxml.jackson.dataformat.xml.XmlMapper
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import io.ktor.http.*
import io.ktor.http.HttpStatusCode.Companion.InternalServerError
import io.ktor.http.HttpStatusCode.Companion.OK
import io.ktor.serialization.jackson.*
import io.ktor.server.application.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.apache.camel.CamelContext
import org.apache.camel.ProducerTemplate
import org.example.model.PayrollResponse
import org.example.model.SimpleSoapBody
import org.example.model.SimpleSoapEnvelope
import org.example.model.TariffResponse
import org.koin.ktor.ext.inject
import org.slf4j.LoggerFactory

fun Application.module() {
    val logger = LoggerFactory.getLogger("Application")

    // Inject dependencies
    val camelContext by inject<CamelContext>()
    val appConfig by inject<AppConfiguration>()

    // Create ProducerTemplate for sending messages to Camel routes
    val producerTemplate: ProducerTemplate = camelContext.createProducerTemplate()

    // Create service
    val aggregationService = AggregationService(producerTemplate, jacksonObjectMapper())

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

    // Configure ObjectMapper
    val objectMapper = ObjectMapper().apply {
        registerModule(JavaTimeModule())
        disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
    }

    // Initialize Camel routes
    try {
        val mainRoute = MainAggregationRoute(appConfig, objectMapper)
        camelContext.addRoutes(mainRoute)
        camelContext.start()
        logger.info("Apache Camel context started successfully")
    } catch (e: Exception) {
        logger.error("Failed to start Camel context", e)
        throw e
    }

    // Configure Ktor plugins
    install(ContentNegotiation) {
        jackson {
            registerModule(JavaTimeModule())
            disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
        }
    }
//
//    install(CallLogging) {
//        level = Level.INFO
//    }
//
//    install(DefaultHeaders) {
//        header("X-Application", "Camel-Aggregator")
//    }
//
//    install(CORS) {
//        allowMethod(HttpMethod.Options)
//        allowMethod(HttpMethod.Get)
//        allowMethod(HttpMethod.Post)
//        allowMethod(HttpMethod.Put)
//        allowMethod(HttpMethod.Delete)
//        allowHeader(HttpHeaders.Authorization)
//        allowHeader(HttpHeaders.ContentType)
//        anyHost()
//    }
//
//    install(StatusPages) {
//        exception<Throwable> { call, cause ->
//            logger.error("Unhandled exception", cause)
//            call.respondText(
//                text = """{"error": "${cause.localizedMessage}"}""",
//                contentType = ContentType.Application.Json,
//                status = HttpStatusCode.InternalServerError
//            )
//        }
//    }

    // Configure routes
    routing {
        port(appConfig.services.appPort) {
            get("/health") {
                val camelStatus = if (camelContext.status.isStarted) "UP" else "DOWN"
                call.respond(
                    OK,
                    mapOf(
                        "camel" to camelStatus,
                        "timestamp" to System.currentTimeMillis()
                    )
                )
            }

            get("/aggregate/{userId}") {
                val userId = call.parameters["userId"]!!

                try {
                    val result = aggregationService.aggregateData(userId)
                    call.respondText(result, ContentType.Application.Json)
                } catch (e: Exception) {
                    logger.error("Error aggregating data for userId: $userId", e)
                    call.respond(
                        InternalServerError,
                        mapOf("error" to e.message)
                    )
                }
            }

        }

        port(appConfig.services.restPort) {
            get("/rest/{userId}") {
                val userId = call.parameters["userId"]?.toLongOrNull() ?: 0L
                val response = TariffResponse(
                    userId = userId,
                    tariffId = "TARIFF_${userId}",
                    tariffName = "Premium Plan",
                    price = 999.99.toBigDecimal(),
                    currency = "RUB",
                    status = "ACTIVE"
                )
                call.respond(OK, response)
            }
        }

        port(appConfig.services.soapPort) {
            post("/soap") {
                try {
                    val xmlText = call.receiveText()
                    logger.info("Received SOAP XML: $xmlText")

                    val soapRequest = xmlMapper.readValue(xmlText, SimpleSoapEnvelope::class.java)
                    val request = soapRequest.body.payrollRequest

                    logger.info("Received SOAP request for userId: ${request?.userId}")

                    val payrollResponse = PayrollResponse(
                        userId = request?.userId ?: 0,
                        message = "Payroll data retrieved successfully for user ${request?.userId}"
                    )

                    val soapResponse = SimpleSoapEnvelope(
                        body = SimpleSoapBody(payrollResponse = payrollResponse)
                    )

                    val responseXml = xmlMapper.writeValueAsString(soapResponse)
                    call.respondText(responseXml, ContentType.Text.Xml, OK)

                } catch (e: Exception) {
                    logger.error("Error processing SOAP request", e)
                    call.respondText(
                        """<Error><message>${e.message}</message></Error>""",
                        ContentType.Text.Xml,
                        InternalServerError
                    )
                }
            }
        }
    }

    // Graceful shutdown
    environment.monitor.subscribe(ApplicationStopping) {
        logger.info("Stopping Camel context...")
        producerTemplate.stop()
        camelContext.stop()
    }
}