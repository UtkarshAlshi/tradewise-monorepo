package com.tradewise.marketdataservice.dto.alphavantage;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class AlphaVantageResponse {

    /** Present instead of data when the key is rate limited or the call needs a premium plan. */
    @JsonProperty("Information")
    private String information;

    @JsonProperty("Note")
    private String note;

    @JsonProperty("Error Message")
    private String errorMessage;

    public String providerMessage() {
        if (errorMessage != null) return errorMessage;
        if (information != null) return information;
        return note;
    }


    @JsonProperty("Global Quote")
    private GlobalQuote globalQuote;
}