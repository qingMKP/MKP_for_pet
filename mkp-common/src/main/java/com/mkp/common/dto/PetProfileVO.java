package com.mkp.common.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class PetProfileVO {
    private Long id;
    private Long userId;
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
    private LocalDateTime createTime;
    /** 是否可以直接用于营养计算（体重是硬门槛） */
    private Boolean nutritionReady;
}
