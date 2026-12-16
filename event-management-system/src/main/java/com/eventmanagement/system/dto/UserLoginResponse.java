package com.eventmanagement.system.dto;

import java.time.LocalDate;

public class UserLoginResponse {

    private Long userId;
    private String name;
    private String email;
    private String role;
    private String adminScope;
    private String adminApplicationStatus;
    private String token;
    private String mobile;
    private String collegeName;
    private String department;
    private Integer year;
    private String profilePhoto;
    private String gender;
    private LocalDate birthDate;
    private String bio;

    public UserLoginResponse(
            Long userId,
            String name,
            String email,
            String role,
            String token,
            String mobile,
            String collegeName,
            String department,
            Integer year) {
        this.userId = userId;
        this.name = name;
        this.email = email;
        this.role = role;
        this.token = token;
        this.mobile = mobile;
        this.collegeName = collegeName;
        this.department = department;
        this.year = year;
    }

    public Long getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getRole() {
        return role;
    }

    public String getAdminScope() { return adminScope; }
    public void setAdminScope(String adminScope) { this.adminScope = adminScope; }
    public String getAdminApplicationStatus() { return adminApplicationStatus; }
    public void setAdminApplicationStatus(String status) { this.adminApplicationStatus = status; }

    public String getToken() {
        return token;
    }

    public String getMobile() { return mobile; }
    public String getCollegeName() { return collegeName; }
    public String getDepartment() { return department; }
    public Integer getYear() { return year; }

    public String getProfilePhoto() {
        return profilePhoto;
    }

    public void setProfilePhoto(String profilePhoto) {
        this.profilePhoto = profilePhoto;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }
}
