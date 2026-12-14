package com.mkp.recipe.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mkp.common.dto.PetProfileSaveDTO;
import com.mkp.common.dto.PetProfileVO;
import com.mkp.common.entity.PetProfile;
import com.mkp.common.exception.BizException;
import com.mkp.common.result.R;
import com.mkp.recipe.mapper.PetProfileMapper;
import com.mkp.recipe.service.PetProfileService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
public class PetProfileServiceImpl implements PetProfileService {

    private final PetProfileMapper profileMapper;

    public PetProfileServiceImpl(PetProfileMapper profileMapper) {
        this.profileMapper = profileMapper;
    }

    @Override
    public R<List<PetProfileVO>> myProfiles(Long userId) {
        if (userId == null) {
            return R.fail(R.UNAUTHORIZED, "未登录");
        }
        List<PetProfile> list = profileMapper.selectList(new LambdaQueryWrapper<PetProfile>()
                .eq(PetProfile::getUserId, userId)
                .orderByDesc(PetProfile::getId));
        List<PetProfileVO> vos = new ArrayList<>();
        for (PetProfile p : list) {
            vos.add(toVO(p));
        }
        return R.ok(vos);
    }

    @Override
    public R<PetProfileVO> detail(Long userId, Long id) {
        PetProfile p = getOwned(userId, id);
        return R.ok(toVO(p));
    }

    @Override
    public R<PetProfileVO> save(Long userId, Long id, PetProfileSaveDTO dto) {
        if (userId == null) {
            return R.fail(R.UNAUTHORIZED, "未登录");
        }
        if (dto.getName() == null || dto.getName().isBlank()) {
            return R.fail("请填写宠物昵称");
        }
        if (dto.getSpecies() == null || dto.getSpecies().isBlank()) {
            return R.fail("请选择物种");
        }
        if (dto.getWeightKg() == null || dto.getWeightKg().signum() <= 0) {
            return R.fail("请填写正确体重（kg），营养计算必需");
        }
        if (dto.getWeightKg().compareTo(BigDecimal.valueOf(100)) > 0) {
            return R.fail("体重看起来不太对，请填写 100kg 以内的数值");
        }

        PetProfile p;
        if (id == null) {
            p = new PetProfile();
            p.setUserId(userId);
        } else {
            p = getOwned(userId, id);
        }
        p.setName(dto.getName().trim());
        p.setSpecies(dto.getSpecies());
        p.setBreed(dto.getBreed());
        p.setBirthday(dto.getBirthday());
        p.setAgeMonth(resolveAgeMonth(dto));
        p.setWeightKg(dto.getWeightKg());
        p.setGender(dto.getGender() == null ? 0 : dto.getGender());
        p.setNeutered(dto.getNeutered() == null ? 2 : dto.getNeutered());
        p.setActivity(dto.getActivity() == null ? 2 : dto.getActivity());
        p.setAllergies(dto.getAllergies());
        p.setDiseases(dto.getDiseases());

        if (id == null) {
            profileMapper.insert(p);
        } else {
            profileMapper.updateById(p);
        }
        return R.ok(toVO(p));
    }

    @Override
    public R<Void> remove(Long userId, Long id) {
        getOwned(userId, id);
        profileMapper.deleteById(id);
        return R.ok();
    }

    @Override
    public PetProfile getOwned(Long userId, Long id) {
        if (userId == null) {
            throw new BizException(R.UNAUTHORIZED, "未登录");
        }
        if (id == null) {
            throw new BizException("请选择一只宠物");
        }
        PetProfile p = profileMapper.selectById(id);
        if (p == null) {
            throw new BizException(R.NOT_FOUND, "宠物档案不存在");
        }
        if (!userId.equals(p.getUserId())) {
            throw new BizException(R.FORBIDDEN, "不能访问他人的宠物档案");
        }
        return p;
    }

    /** 有生日就按生日算月龄（更准），否则用用户填的月龄 */
    private Integer resolveAgeMonth(PetProfileSaveDTO dto) {
        if (dto.getBirthday() != null) {
            long months = ChronoUnit.MONTHS.between(dto.getBirthday(), LocalDate.now());
            return (int) Math.max(0, months);
        }
        return dto.getAgeMonth() == null ? 0 : dto.getAgeMonth();
    }

    private PetProfileVO toVO(PetProfile p) {
        PetProfileVO vo = new PetProfileVO();
        vo.setId(p.getId());
        vo.setUserId(p.getUserId());
        vo.setName(p.getName());
        vo.setSpecies(p.getSpecies());
        vo.setBreed(p.getBreed());
        vo.setBirthday(p.getBirthday());
        vo.setAgeMonth(p.getAgeMonth());
        vo.setWeightKg(p.getWeightKg());
        vo.setGender(p.getGender());
        vo.setNeutered(p.getNeutered());
        vo.setActivity(p.getActivity());
        vo.setAllergies(p.getAllergies());
        vo.setDiseases(p.getDiseases());
        vo.setCreateTime(p.getCreateTime());
        vo.setNutritionReady(p.getWeightKg() != null && p.getWeightKg().signum() > 0);
        return vo;
    }
}
