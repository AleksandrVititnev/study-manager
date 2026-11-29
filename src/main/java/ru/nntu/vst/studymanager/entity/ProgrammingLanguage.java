package ru.nntu.vst.studymanager.entity;

import io.jmix.core.metamodel.datatype.EnumClass;

public enum ProgrammingLanguage implements EnumClass<String> {
    JAVA, PYTHON, C, CPP, CSHARP, JAVASCRIPT, TYPESCRIPT, SQL, HTML, CSS;

    @Override
    public String getId() {
        return name();
    }

    public static ProgrammingLanguage fromId(String id) {
        if (id == null) return null;
        for (ProgrammingLanguage value : values()) {
            if (value.getId().equals(id)) return value;
        }
        return null;
    }
}
