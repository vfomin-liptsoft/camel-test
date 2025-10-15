package org.example.model

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlRootElement

@JacksonXmlRootElement(localName = "Envelope")
data class SimpleSoapEnvelope(
    @JacksonXmlProperty(localName = "Body")
    val body: SimpleSoapBody
)

data class SimpleSoapBody(
    @JacksonXmlProperty(localName = "PayrollRequest")
    val payrollRequest: PayrollRequest? = null,

    @JacksonXmlProperty(localName = "PayrollResponse")
    val payrollResponse: PayrollResponse? = null
)

data class PayrollRequest(
    @JacksonXmlProperty(localName = "userId")
    val userId: Long = 0
)

data class PayrollResponse(
    @JacksonXmlProperty(localName = "userId")
    val userId: Long = 0,

    @JacksonXmlProperty(localName = "message")
    val message: String? = null
)