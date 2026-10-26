package com.igodating.commons.validation;

import com.igodating.commons.validation.validators.NotAllNullFieldsValidator;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Target({ElementType.TYPE, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = NotAllNullFieldsValidator.class)
@Documented
public @interface NotAllNullFields {


    String[] fields();


    String message() default "";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

}
