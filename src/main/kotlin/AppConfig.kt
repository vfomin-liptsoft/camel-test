package org.example

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.apache.camel.CamelContext
import org.apache.camel.component.kafka.KafkaComponent
import org.apache.camel.component.kafka.KafkaConfiguration
import org.apache.camel.impl.DefaultCamelContext
import org.koin.dsl.module
import javax.sql.DataSource

data class AppConfiguration(
    val database: DatabaseConfig,
    val kafka: KafkaConfig,
    val services: ServicesConfig
)

data class DatabaseConfig(
    val url: String = System.getenv("DB_URL") ?: "jdbc:oracle:thin:@10.128.3.6:2521/DEVCFT",
    val user: String = System.getenv("DB_USER") ?: "sys as sysdba",
    val password: String = System.getenv("DB_PASSWORD") ?: "oracle_password",
    val driver: String = "oracle.jdbc.driver.OracleDriver",
    val maxPoolSize: Int = 10
)

data class KafkaConfig(
    val brokers: String = System.getenv("KAFKA_BROKERS") ?: "https://sandbox5.dev.lipt-soft.ru:7395",
    val topic: String = System.getenv("KAFKA_TOPIC") ?: "camel-data",
    val groupId: String = "camel-aggregator-group",
    val autoOffsetReset: String = "latest"
)

data class ServicesConfig(
    val appPort: Int = (System.getenv("APP_PORT") ?: "8080").toInt(),
    val restPort: Int = (System.getenv("REST_PORT") ?: "8081").toInt(),
    val soapPort: Int = (System.getenv("SOAP_PORT") ?: "8082").toInt(),

    val restUrl: String = System.getenv("REST_URL") ?: "http://localhost:$restPort",
    val soapUrl: String = System.getenv("SOAP_URL") ?: "http://localhost:$soapPort",

    val connectTimeout: Int = 5000,
    val readTimeout: Int = 10000
)

object ConfigModule {
    val module = module {
        single {
            AppConfiguration(
                database = DatabaseConfig(),
                kafka = KafkaConfig(),
                services = ServicesConfig()
            )
        }

        single<DataSource> {
            createDataSource(get<AppConfiguration>().database)
        }

        single {
            createCamelContext(get(), get())
        }
    }

    private fun createDataSource(config: DatabaseConfig): DataSource {
        val hikariConfig = HikariConfig().apply {
            jdbcUrl = config.url
            username = config.user
            password = config.password
            driverClassName = config.driver
            maximumPoolSize = config.maxPoolSize
            minimumIdle = 2
            connectionTimeout = 30000
            idleTimeout = 600000
            maxLifetime = 1800000
            isAutoCommit = true
        }
        return HikariDataSource(hikariConfig)
    }

    private fun createCamelContext(dataSource: DataSource, appConfig: AppConfiguration): CamelContext {
        val context = DefaultCamelContext()

        // Configure Kafka component
        val kafkaComponent = KafkaComponent()
        val kafkaConfig = KafkaConfiguration().apply {
            brokers = appConfig.kafka.brokers
            groupId = appConfig.kafka.groupId
            keySerializer = "org.apache.kafka.common.serialization.StringSerializer"
            valueSerializer = "org.apache.kafka.common.serialization.StringSerializer"
            autoOffsetReset = appConfig.kafka.autoOffsetReset
        }
        kafkaComponent.configuration = kafkaConfig
        context.addComponent("kafka", kafkaComponent)

        // Register DataSource for SQL component
        context.registry.bind("dataSource", dataSource)

        return context
    }
}