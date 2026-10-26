package com.igodating.commons.utils;

public class SignException extends RuntimeException {

    public SignException(String message, Throwable cause) {
        super(message, cause);
    }

    public SignException(Throwable cause) {
        super(cause);
    }
}
