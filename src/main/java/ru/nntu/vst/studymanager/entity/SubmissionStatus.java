package ru.nntu.vst.studymanager.entity;

import io.jmix.core.metamodel.datatype.EnumClass;

import org.springframework.lang.Nullable;

public enum SubmissionStatus implements EnumClass<String> {

    SUBMITTED("SUBMITTED"),
    GRADED("GRADED"),
    RETURNED("RETURNED");

    private final String id;

    SubmissionStatus(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    @Nullable
    public static SubmissionStatus fromId(String id) {
        for (SubmissionStatus at : SubmissionStatus.values()) {
            if (at.getId().equals(id)) {
                return at;
            }
        }
        return null;
    }
}