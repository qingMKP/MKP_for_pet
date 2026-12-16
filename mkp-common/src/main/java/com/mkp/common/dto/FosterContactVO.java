package com.mkp.common.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 用户已保存的一条常用寄养信息（地址 / 电话 / 环境），供申请表单快捷填入 */
@Data
public class FosterContactVO {
    private Long id;
    private String address;
    private String contactPhone;
    private String envNote;
    private List<String> envImages;
    private LocalDateTime updateTime;
}
