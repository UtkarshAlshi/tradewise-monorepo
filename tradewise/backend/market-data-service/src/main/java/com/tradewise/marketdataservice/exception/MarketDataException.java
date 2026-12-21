package com.tradewise.marketdataservice.exception;

import org.springframework.http.HttpStatus;

/** A market data failure with the HTTP status the API should answer with. */
public class MarketDataException extends RuntimeException {

    private final HttpStatus status;

    public MarketDataException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
