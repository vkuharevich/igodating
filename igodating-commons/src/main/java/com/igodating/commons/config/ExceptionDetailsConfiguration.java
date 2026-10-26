package com.igodating.commons.config;

import com.igodating.commons.utils.DetailExceptionToStringConverter;
import com.igodating.commons.utils.EmptyExceptionToStringConverter;
import com.igodating.commons.utils.ExceptionToStringConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;

public class ExceptionDetailsConfiguration {

    @Bean
    @Profile("dev")
    public ExceptionToStringConverter detailExceptionToStringConverter() {
        return new DetailExceptionToStringConverter();
    }

    @Bean
    @Profile("!dev")
    public ExceptionToStringConverter emptyExceptionToStringConverter() {
        return new EmptyExceptionToStringConverter();
    }
}
