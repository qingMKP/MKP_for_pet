package com.mkp.common.dto;

public class PetServiceAskDTO {
    /** 可选：宠物档案 id。传了就以档案里的数据为准，表单字段会被覆盖 */
    private Long petProfileId;
    private String species;
    private String breed;
    private Integer ageMonth;
    private Double weightKg;
    private Integer gender;
    private String extra;

    public String getSpecies() { return species; }
    public Long getPetProfileId() { return petProfileId; }
    public void setPetProfileId(Long petProfileId) { this.petProfileId = petProfileId; }
    public void setSpecies(String species) { this.species = species; }
    public String getBreed() { return breed; }
    public void setBreed(String breed) { this.breed = breed; }
    public Integer getAgeMonth() { return ageMonth; }
    public void setAgeMonth(Integer ageMonth) { this.ageMonth = ageMonth; }
    public Double getWeightKg() { return weightKg; }
    public void setWeightKg(Double weightKg) { this.weightKg = weightKg; }
    public Integer getGender() { return gender; }
    public void setGender(Integer gender) { this.gender = gender; }
    public String getExtra() { return extra; }
    public void setExtra(String extra) { this.extra = extra; }
}
