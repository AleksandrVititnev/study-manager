package ru.nntu.vst.studymanager.security;

import io.jmix.security.role.annotation.ResourceRole;

@ResourceRole(name = "InstructorRole", code = InstructorRole.CODE)
public interface InstructorRole {
    String CODE = "instructor-role";
}