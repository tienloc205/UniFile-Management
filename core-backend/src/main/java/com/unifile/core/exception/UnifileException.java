package com.unifile.core.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Base exception for all business errors in UniFile.
 */
@Getter
public class UnifileException extends RuntimeException {

    private final String errorCode;
    private final HttpStatus httpStatus;

    public UnifileException(String errorCode, String message, HttpStatus httpStatus) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }

    public static UnifileException notFound(String message) {
        return new UnifileException("FILE_NOT_FOUND", message, HttpStatus.NOT_FOUND);
    }

    public static UnifileException unauthorized(String message) {
        return new UnifileException("UNAUTHENTICATED", message, HttpStatus.UNAUTHORIZED);
    }

    public static UnifileException accessDenied(String message) {
        return new UnifileException("ACCESS_DENIED", message, HttpStatus.FORBIDDEN);
    }

    public static UnifileException unsupportedOperation(String message) {
        return new UnifileException("UNSUPPORTED_OPERATION", message, HttpStatus.NOT_IMPLEMENTED);
    }

    public static UnifileException providerUnavailable(String message) {
        return new UnifileException("PROVIDER_UNAVAILABLE", message, HttpStatus.BAD_GATEWAY);
    }

    public static UnifileException validationError(String message) {
        return new UnifileException("VALIDATION_ERROR", message, HttpStatus.UNPROCESSABLE_ENTITY);
    }

    public static UnifileException conflict(String message) {
        return new UnifileException("CONFLICT", message, HttpStatus.CONFLICT);
    }

    public static UnifileException internalError(String message) {
        return new UnifileException("INTERNAL_SERVER_ERROR", message, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
