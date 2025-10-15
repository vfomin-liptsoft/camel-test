package org.example.model

data class AggregatedResponse(
    val userId: Long,
    val accountData: Account? = null,
    val restData: TariffResponse? = null,
    val soapData: PayrollResponse? = null
)