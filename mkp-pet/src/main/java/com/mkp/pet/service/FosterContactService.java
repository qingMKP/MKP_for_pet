package com.mkp.pet.service;

import com.mkp.common.dto.FosterContactVO;
import com.mkp.common.dto.FosterContactSaveDTO;
import com.mkp.common.result.R;

import java.util.List;

/**
 * 寄养申请快捷输入：记住用户上次填写的地址 / 电话 / 环境信息。
 */
public interface FosterContactService {

    /** 当前用户已保存的常用寄养信息列表（最近使用的在前） */
    R<List<FosterContactVO>> listMine(Long userId);

    /** 删除自己的一条常用寄养信息 */
    R<Void> deleteMine(Long userId, Long id);

    /** 手动新增常用信息；同地址+电话已存在时覆盖其环境说明/照片 */
    R<FosterContactVO> saveMine(Long userId, FosterContactSaveDTO dto);

    /** 手动编辑自己的一条常用信息 */
    R<FosterContactVO> updateMine(Long userId, Long id, FosterContactSaveDTO dto);

    /**
     * 申请成功时自动保存：同一个「地址 + 电话」视为一条，环境说明/照片更新；不同的地址/电话新增一条。
     * 失败只记日志，不影响申请本身——记住信息只是便利功能。
     */
    void saveFromApply(Long userId, String address, String contactPhone, String envImages, String envNote);
}
