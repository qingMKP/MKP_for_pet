package com.mkp.common.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户常用的寄养环境信息（一人一条）。
 * 首次提交寄养申请成功时自动保存，方便下次申请快速带入。
 */
@Data
@TableName("mkp_foster_contact")
public class FosterContact {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String address;
    private String contactPhone;
    private String envNote;
    /** 环境照片，逗号分隔 */
    private String envImages;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
