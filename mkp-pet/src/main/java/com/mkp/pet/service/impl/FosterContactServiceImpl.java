package com.mkp.pet.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mkp.common.dto.FosterContactSaveDTO;
import com.mkp.common.dto.FosterContactVO;
import com.mkp.common.entity.FosterContact;
import com.mkp.common.result.R;
import com.mkp.pet.mapper.FosterContactMapper;
import com.mkp.pet.service.FosterContactService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class FosterContactServiceImpl implements FosterContactService {

    private static final Logger log = LoggerFactory.getLogger(FosterContactServiceImpl.class);
    /** 列表最多展示多少条常用信息 */
    private static final int MAX_LIST = 20;

    private final FosterContactMapper mapper;

    public FosterContactServiceImpl(FosterContactMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public R<List<FosterContactVO>> listMine(Long userId) {
        if (userId == null) {
            return R.fail(R.UNAUTHORIZED, "未登录");
        }
        List<FosterContact> rows = mapper.selectList(new LambdaQueryWrapper<FosterContact>()
                .eq(FosterContact::getUserId, userId)
                .orderByDesc(FosterContact::getUpdateTime)
                .orderByDesc(FosterContact::getId)
                .last("LIMIT " + MAX_LIST));
        List<FosterContactVO> vos = new ArrayList<>();
        for (FosterContact row : rows) {
            vos.add(toVO(row));
        }
        return R.ok(vos);
    }

    @Override
    public R<Void> deleteMine(Long userId, Long id) {
        if (userId == null) {
            return R.fail(R.UNAUTHORIZED, "未登录");
        }
        FosterContact row = mapper.selectById(id);
        if (row == null) {
            return R.fail(R.NOT_FOUND, "该常用信息不存在");
        }
        if (!row.getUserId().equals(userId)) {
            return R.fail(R.FORBIDDEN, "无权删除他人的常用信息");
        }
        mapper.deleteById(id);
        return R.ok();
    }

    @Override
    public R<FosterContactVO> saveMine(Long userId, FosterContactSaveDTO dto) {
        return doSave(userId, null, dto);
    }

    @Override
    public R<FosterContactVO> updateMine(Long userId, Long id, FosterContactSaveDTO dto) {
        return doSave(userId, id, dto);
    }

    /**
     * 手动新增 / 编辑的统一逻辑。
     * 地址和手机号是「这条常用信息」的标识：新增时若同地址+电话已存在则覆盖环境说明/照片；
     * 编辑时若改成了另一条已存在的地址+电话，则拒绝，避免出现两条一样的数据。
     */
    private R<FosterContactVO> doSave(Long userId, Long id, FosterContactSaveDTO dto) {
        if (userId == null) {
            return R.fail(R.UNAUTHORIZED, "未登录");
        }
        String addr = dto.getAddress() == null ? "" : dto.getAddress().trim();
        if (addr.isEmpty()) {
            return R.fail("请填写常用地址");
        }
        if (addr.length() > 200) {
            return R.fail("地址不能超过 200 字");
        }
        String phone = dto.getContactPhone() == null ? "" : dto.getContactPhone().trim();
        if (!phone.matches("^1[3-9]\\d{9}$")) {
            return R.fail("请填写正确的 11 位手机号");
        }
        String note = dto.getEnvNote() == null ? "" : dto.getEnvNote().trim();
        if (note.length() > 500) {
            return R.fail("环境说明不能超过 500 字");
        }
        List<String> images = new ArrayList<>();
        if (dto.getEnvImages() != null) {
            for (String s : dto.getEnvImages()) {
                if (s != null && !s.isBlank()) {
                    images.add(s.trim());
                }
            }
        }
        if (images.size() > 6) {
            return R.fail("环境照片最多 6 张");
        }
        String joined = String.join(",", images);
        if (joined.length() > 2000) {
            return R.fail("环境照片链接总长度过长，请减少数量");
        }

        if (id == null) {
            FosterContact existing = mapper.selectOne(new LambdaQueryWrapper<FosterContact>()
                    .eq(FosterContact::getUserId, userId)
                    .eq(FosterContact::getAddress, addr)
                    .eq(FosterContact::getContactPhone, phone)
                    .last("LIMIT 1"));
            if (existing != null) {
                existing.setEnvNote(note);
                existing.setEnvImages(joined);
                mapper.updateById(existing);
                return R.ok(toVO(mapper.selectById(existing.getId())));
            }
        } else {
            FosterContact row = mapper.selectById(id);
            if (row == null) {
                return R.fail(R.NOT_FOUND, "该常用信息不存在");
            }
            if (!row.getUserId().equals(userId)) {
                return R.fail(R.FORBIDDEN, "无权修改他人的常用信息");
            }
            FosterContact dup = mapper.selectOne(new LambdaQueryWrapper<FosterContact>()
                    .eq(FosterContact::getUserId, userId)
                    .eq(FosterContact::getAddress, addr)
                    .eq(FosterContact::getContactPhone, phone)
                    .ne(FosterContact::getId, id)
                    .last("LIMIT 1"));
            if (dup != null) {
                return R.fail("已存在相同地址和电话的常用信息");
            }
            row.setAddress(addr);
            row.setContactPhone(phone);
            row.setEnvNote(note);
            row.setEnvImages(joined);
            mapper.updateById(row);
            return R.ok(toVO(mapper.selectById(id)));
        }

        FosterContact row = new FosterContact();
        row.setUserId(userId);
        row.setAddress(addr);
        row.setContactPhone(phone);
        row.setEnvNote(note);
        row.setEnvImages(joined);
        try {
            mapper.insert(row);
        } catch (DuplicateKeyException e) {
            return R.fail("已存在相同或相近地址和电话的常用信息");
        }
        return R.ok(toVO(mapper.selectById(row.getId())));
    }

    @Override
    public void saveFromApply(Long userId, String address, String contactPhone,
                              String envImages, String envNote) {
        if (userId == null) {
            return;
        }
        String addr = address == null ? "" : address.trim();
        String phone = contactPhone == null ? "" : contactPhone.trim();
        if (addr.isEmpty() || phone.isEmpty()) {
            return;
        }
        try {
            FosterContact row = mapper.selectOne(new LambdaQueryWrapper<FosterContact>()
                    .eq(FosterContact::getUserId, userId)
                    .eq(FosterContact::getAddress, addr)
                    .eq(FosterContact::getContactPhone, phone)
                    .last("LIMIT 1"));
            boolean isNew = row == null;
            if (isNew) {
                row = new FosterContact();
                row.setUserId(userId);
                row.setAddress(addr);
                row.setContactPhone(phone);
            }
            row.setEnvImages(envImages == null ? "" : envImages);
            row.setEnvNote(envNote == null ? "" : envNote);
            if (isNew) {
                mapper.insert(row);
            } else {
                mapper.updateById(row);
            }
        } catch (Exception e) {
            // 记住常用信息属于便利功能，失败不应影响申请提交
            log.warn("保存常用寄养信息失败 userId={}：{}", userId, e.getMessage());
        }
    }

    private FosterContactVO toVO(FosterContact row) {
        FosterContactVO vo = new FosterContactVO();
        vo.setId(row.getId());
        vo.setAddress(row.getAddress());
        vo.setContactPhone(row.getContactPhone());
        vo.setEnvNote(row.getEnvNote());
        vo.setUpdateTime(row.getUpdateTime());
        List<String> images = new ArrayList<>();
        if (row.getEnvImages() != null && !row.getEnvImages().isBlank()) {
            for (String s : row.getEnvImages().split(",")) {
                if (!s.isBlank()) {
                    images.add(s.trim());
                }
            }
        }
        vo.setEnvImages(images);
        return vo;
    }
}
