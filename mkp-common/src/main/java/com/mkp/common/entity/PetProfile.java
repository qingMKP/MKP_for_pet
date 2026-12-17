package com.mkp.common.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 宠物档案。
 *
 * 是「智能食谱」与「宠物服务」两个 AI 节点的共同前置数据：没有体重就算不出每日热量，
 * 没有绝育状态就定不了能量系数。建档入口在个人中心「我的宠物」，两个节点只读不写；
 * AI 配餐也支持一次性的临时宠物信息，不会写进这张表。
 */
@Data
@TableName("mkp_pet_profile")
public class PetProfile {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    /** 宠物昵称 */
    private String name;
    /** 物种：猫 / 狗 / 其他 */
    private String species;
    private String breed;
    private LocalDate birthday;
    /** 月龄（建档时按生日折算，便于直接参与计算） */
    private Integer ageMonth;
    private BigDecimal weightKg;
    /** 0=未知 1=公 2=母 */
    private Integer gender;
    /** 0=未绝育 1=已绝育 2=未知（影响能量系数） */
    private Integer neutered;
    /** 活动量：1=低 2=中 3=高（影响能量系数） */
    private Integer activity;
    /** 过敏原，逗号分隔 */
    private String allergies;
    /** 慢性病，逗号分隔（肾病/胰腺炎/糖尿病等） */
    private String diseases;

    @TableLogic
    private Integer deleted;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
