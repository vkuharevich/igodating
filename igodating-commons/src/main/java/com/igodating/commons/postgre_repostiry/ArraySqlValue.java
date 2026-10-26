package com.igodating.commons.postgre_repostiry;

import org.springframework.jdbc.core.SqlTypeValue;
import org.springframework.jdbc.core.StatementCreatorUtils;
import org.springframework.jdbc.support.SqlValue;

import java.sql.Array;
import java.sql.JDBCType;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class ArraySqlValue implements SqlValue {

    private static final Map<Class<?>, String> predefinedClassesToDb = Map.of(Duration.class, "interval");
    private final Object[] arr;
    private final String dbTypeName;

    private ArraySqlValue(final Object[] arr, final String dbTypeName) {
        this.arr = Objects.requireNonNull(arr);
        this.dbTypeName = Objects.requireNonNull(dbTypeName);
    }

    public static ArraySqlValue create(final Object[] arr) {
        return new ArraySqlValue(arr, determineDbTypeName(arr));
    }

    public static ArraySqlValue create(final Collection<?> collection, Class<?> collectionClass) {
        String dbTypeName = predefinedClassesToDb.get(collectionClass);
        if (dbTypeName == null) {
            dbTypeName = determineDbTypeName(collectionClass);
        }
        return new ArraySqlValue(collection.toArray(), dbTypeName);
    }

    public static ArraySqlValue create(final Object[] arr, final String dbTypeName) {
        return new ArraySqlValue(arr, dbTypeName);
    }

    private static String determineDbTypeName(final Object[] arr) {
        return determineDbTypeName(arr.getClass().getComponentType());
    }

    private static String determineDbTypeName(Class<?> componentType) {
        final int sqlParameterType =
                StatementCreatorUtils.javaTypeToSqlParameterType(componentType);
        if (SqlTypeValue.TYPE_UNKNOWN == sqlParameterType) {
            return JDBCType.OTHER.getName().toLowerCase(Locale.US);
        }
        final JDBCType jdbcTypeToUse = JDBCType.valueOf(sqlParameterType);
        return jdbcTypeToUse.getName().toLowerCase(Locale.US);
    }

    @Override
    public void setValue(final PreparedStatement ps, final int paramIndex) throws SQLException {
        final Array arrayValue = ps.getConnection().createArrayOf(dbTypeName, arr);
        ps.setArray(paramIndex, arrayValue);
    }

    @Override
    public void cleanup() {
    }
}
