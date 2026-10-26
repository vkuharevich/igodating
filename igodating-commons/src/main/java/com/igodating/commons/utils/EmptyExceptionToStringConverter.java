package com.igodating.commons.utils;

public class EmptyExceptionToStringConverter implements ExceptionToStringConverter {
    @Override
    public String convert(Exception e) {
        return null;
    }
}
