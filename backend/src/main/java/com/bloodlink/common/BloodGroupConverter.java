package com.bloodlink.common;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Persists {@link BloodGroup} as its display code ("A+") to satisfy the DB CHECK constraints. */
@Converter(autoApply = true)
public class BloodGroupConverter implements AttributeConverter<BloodGroup, String> {

    @Override
    public String convertToDatabaseColumn(BloodGroup attribute) {
        return attribute == null ? null : attribute.code();
    }

    @Override
    public BloodGroup convertToEntityAttribute(String dbData) {
        return dbData == null ? null : BloodGroup.fromCode(dbData);
    }
}
