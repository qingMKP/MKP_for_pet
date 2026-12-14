package com.mkp.common.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class PetProfileSaveDTO {
    private String name;
    private String species;
    private String breed;
    private LocalDate birthday;
    private Integer ageMonth;
    private BigDecimal weightKg;
    private Integer gender;
    private Integer neutered;
    private Integer activity;
    private String allergies;
    private String diseases;
}
