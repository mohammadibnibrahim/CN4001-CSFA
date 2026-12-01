package com.csfa.csfa.model;

public class User {

    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_STUDENT = "STUDENT";

    private final long id;
    private final String username;
    private final String role;
    private final String fullName;
    private final String phone;
    private final String email;
    private final String parentName;
    private final String parentPhone;
    private final String parentEmail;

    public User(long id, String username, String role, String fullName, String phone, String email,
                String parentName, String parentPhone, String parentEmail) {
        this.id = id;
        this.username = username;
        this.role = role;
        this.fullName = fullName;
        this.phone = phone;
        this.email = email;
        this.parentName = parentName;
        this.parentPhone = parentPhone;
        this.parentEmail = parentEmail;
    }

    public long getId() { return id; }
    public String getUsername() { return username; }
    public String getRole() { return role; }
    public String getFullName() { return fullName == null || fullName.isEmpty() ? username : fullName; }
    public String getPhone() { return phone == null ? "" : phone; }
    public String getEmail() { return email == null ? "" : email; }
    public String getParentName() { return parentName == null ? "" : parentName; }
    public String getParentPhone() { return parentPhone == null ? "" : parentPhone; }
    public String getParentEmail() { return parentEmail == null ? "" : parentEmail; }
    public boolean isAdmin() { return ROLE_ADMIN.equals(role); }
    public boolean isStudent() { return ROLE_STUDENT.equals(role); }

    public static boolean isValidRole(String role) {
        return ROLE_ADMIN.equals(role) || ROLE_STUDENT.equals(role);
    }
}
