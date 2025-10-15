package org.example

import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.netty.handler.codec.http.HttpObjectDecoder.*
import io.netty.handler.codec.http.HttpServerCodec
import org.koin.core.context.startKoin

/**
 * tariff -> rest;
 * payroll -> soap;
 * account -> sql (oracle?);
 * notification -> broker;
 */
fun main() {
    startKoin {
        modules(ConfigModule.module)
    }

    embeddedServer(
        Netty,
        applicationEngineEnvironment {
            connector {
                port = 8080
            }
            connector {
                port = 8081
            }
            connector {
                port = 8082
            }
            module {
                module()
            }
        }, configure = {
            httpServerCodec = {
                HttpServerCodec(
                    DEFAULT_MAX_INITIAL_LINE_LENGTH,
                    DEFAULT_MAX_HEADER_SIZE,
                    DEFAULT_MAX_CHUNK_SIZE,
                    DEFAULT_VALIDATE_HEADERS,
                    DEFAULT_INITIAL_BUFFER_SIZE,
                    true,
                )
            }
        })
        .start(wait = true)
}