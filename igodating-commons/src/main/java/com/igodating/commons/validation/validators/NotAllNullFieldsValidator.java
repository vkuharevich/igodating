package com.igodating.commons.validation.validators;

import com.igodating.commons.validation.NotAllNullFields;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import lombok.SneakyThrows;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Field;
import java.util.Objects;

public class NotAllNullFieldsValidator implements ConstraintValidator<NotAllNullFields, Object> {

    private String[] fields;

    @Override
    public void initialize(NotAllNullFields constraintAnnotation) {
        fields = constraintAnnotation.fields();
    }

    @Override
    public boolean isValid(Object value, ConstraintValidatorContext context) {

        for (String field : fields) {
            final Object fieldValue = this.getFieldValue(value, field);
            if (fieldValue != null) {
                return true;
            }
        }
        return false;
    }

    @SneakyThrows
    private Object getFieldValue(Object object, String fieldName) {
        Class<?> clazz = object.getClass();
        Field field = ReflectionUtils.findField(clazz, fieldName);
        ReflectionUtils.makeAccessible(Objects.requireNonNull(field));
        return field.get(object);
    }
}
