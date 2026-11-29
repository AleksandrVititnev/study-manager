package ru.nntu.vst.studymanager.entity;

import io.jmix.core.metamodel.datatype.EnumClass;

public enum AnswerType implements EnumClass<String> {
    TEXT, CODE;

    @Override
    public String getId() {
        return name();
    }

    public static AnswerType fromId(String id) {
        if (id == null) return null;
        for (AnswerType value : values()) {
            if (value.getId().equals(id)) return value;
        }
        return null;
    }
}
