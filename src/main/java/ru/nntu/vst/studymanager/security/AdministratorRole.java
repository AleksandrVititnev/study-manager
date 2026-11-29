package ru.nntu.vst.studymanager.security;

import io.jmix.security.role.annotation.ResourceRole;

@ResourceRole(name = "AdministratorRole", code = AdministratorRole.CODE)
public interface AdministratorRole {
    String CODE = "administrator-role";
}