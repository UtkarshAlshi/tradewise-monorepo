package com.tradewise.backtestingservice.exception;

import org.springframework.http.HttpStatus;

/** A backtest failure carrying the status to return (e.g. propagated from a downstream service). */
public class BacktestException extends RuntimeException {

    private final HttpStatus status;

    public BacktestException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
