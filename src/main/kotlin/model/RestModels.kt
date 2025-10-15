package org.example.model

import com.fasterxml.jackson.annotation.JsonProperty
import java.math.BigDecimal

data class TariffResponse(
    @JsonProperty("userId")
    val userId: Long,

    @JsonProperty("tariffId")
    val tariffId: String,

    @JsonProperty("tariffName")
    val tariffName: String,

    @JsonProperty("price")
    val price: BigDecimal,

    @JsonProperty("currency")
    val currency: String,

    @JsonProperty("status")
    val status: String
)