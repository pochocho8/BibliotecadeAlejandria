package com.alejandria.bookstore.dto;

import java.time.LocalDateTime;

public class AuthorDTO {
    private Integer id;
    private String name;
    private String nationality;
    private Integer birthYear;
    private LocalDateTime createdAt;

    public AuthorDTO() {
    }

    public AuthorDTO(Integer id, String name, String nationality, Integer birthYear, LocalDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.nationality = nationality;
        this.birthYear = birthYear;
        this.createdAt = createdAt;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getNationality() {
        return nationality;
    }

    public void setNationality(String nationality) {
        this.nationality = nationality;
    }

    public Integer getBirthYear() {
        return birthYear;
    }

    public void setBirthYear(Integer birthYear) {
        this.birthYear = birthYear;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}