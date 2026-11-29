package ru.nntu.vst.studymanager.security;

import io.jmix.security.role.annotation.ResourceRole;

@ResourceRole(name = "StudentRole", code = StudentRole.CODE)
public interface StudentRole {
    String CODE = "student-role";
}