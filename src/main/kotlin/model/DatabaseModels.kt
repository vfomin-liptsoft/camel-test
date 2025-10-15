package org.example.model

import java.math.BigDecimal

data class Account(
    val id: Long? = null,
    val userId: Long? = null,
    val accountNumber: String? = null,
    val amount: BigDecimal? = null,
    val currency: String? = null,
)