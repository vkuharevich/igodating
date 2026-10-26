package com.igodating.commons.utils;

import org.apache.commons.lang3.exception.ExceptionUtils;

public class DetailExceptionToStringConverter implements ExceptionToStringConverter {

    @Override
    public String convert(Exception e) {
        return ExceptionUtils.getStackTrace(e);
    }
}
