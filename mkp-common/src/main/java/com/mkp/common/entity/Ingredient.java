package com.mkp.common.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 食材营养库（营养值均按每 100g 生重记录）。
 *
 * 它是营养引擎的数据基础：模型给出的「鸡胸肉 80g」必须回到这张表里查营养值，
 * 热量一律由系统算，不采信模型报的数字。
 */
@Data
@TableName("mkp_ingredient")
public class Ingredient {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    /** 别名，逗号分隔（模型可能写成「鸡胸」「鸡脯肉」） */
    private String alias;
    /** 适用物种：all / cat / dog */
    private String speciesScope;
    /** 分类：meat/fish/veg/grain/fruit/dairy/supplement */
    private String category;
    /** 每 100g 热量（kcal） */
    private BigDecimal kcal;
    /** 每 100g 粗蛋白（g） */
    private BigDecimal proteinG;
    /** 每 100g 粗脂肪（g） */
    private BigDecimal fatG;
    /** 每 100g 碳水（g） */
    private BigDecimal carbG;
    /** 每 100g 钙（mg） */
    private BigDecimal calciumMg;
    /** 每 100g 磷（mg） */
    private BigDecimal phosphorusMg;
    /** 1=宠物禁忌食材（洋葱/葡萄等），生成时直接剔除 */
    private Integer forbidden;
    private String forbiddenReason;
    private String note;

    @TableLogic
    private Integer deleted;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
