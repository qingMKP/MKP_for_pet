package com.mkp.common.dto;

import lombok.Data;

import java.util.List;

/** 手动新增 / 编辑常用寄养信息的入参 */
@Data
public class FosterContactSaveDTO {
    private String address;
    private String contactPhone;
    private String envNote;
    private List<String> envImages;
}
