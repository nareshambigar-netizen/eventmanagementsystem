package com.eventmanagement.system.dto;

import java.time.LocalDate;

public class UserResponse {

    private Long userId;
    private String name;
    private String email;
    private String mobile;
    private String username;
    private String role;
    private String adminScope;
    private String adminApplicationStatus;
    private boolean whatsappOptIn;
    private String collegeName;
    private String department;
    private Integer year;
    private String accountStatus;
    private String profilePhoto;
    private String gender;
    private LocalDate birthDate;
    private String bio;

    public UserResponse(
            Long userId,
            String name,
            String email,
            String mobile,
            String role,
            String collegeName,
            String department,
            Integer year) {

        this.userId = userId;
        this.name = name;
        this.email = email;
        this.mobile = mobile;
        this.role = role;
        this.collegeName = collegeName;
        this.department = department;
        this.year = year;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getMobile() {
        return mobile;
    }

    public void setMobile(String mobile) {
        this.mobile = mobile;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getAdminScope() { return adminScope; }
    public void setAdminScope(String adminScope) { this.adminScope = adminScope; }
    public String getAdminApplicationStatus() { return adminApplicationStatus; }
    public void setAdminApplicationStatus(String status) { this.adminApplicationStatus = status; }
    public boolean isWhatsappOptIn() { return whatsappOptIn; }
    public void setWhatsappOptIn(boolean value) { this.whatsappOptIn = value; }

    public String getAccountStatus() {
        return accountStatus;
    }

    public void setAccountStatus(String accountStatus) {
        this.accountStatus = accountStatus;
    }

    public String getCollegeName() {
        return collegeName;
    }

    public void setCollegeName(String collegeName) {
        this.collegeName = collegeName;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public Integer getYear() {
        return year;
    }

    public void setYear(Integer year) {
        this.year = year;
    }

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
