package com.mkp.recipe.controller;

import com.mkp.common.dto.PetProfileVO;
import com.mkp.common.result.R;
import com.mkp.recipe.service.PetProfileService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 服务间内部接口：给 mkp-pet-service 读宠物档案用。
 *
 * 网关只路由 /api/**，本路径不对外暴露；再用 X-Internal-Token 做一层最小防护，
 * 并且仍然校验「档案属于该用户」，不因为是内部调用就放开归属。
 */
@RestController
@RequestMapping("/internal/pet-profile")
public class InternalPetProfileController {

    private final PetProfileService petProfileService;

    @Value("${mkp.internal.token:}")
    private String internalToken;

    public InternalPetProfileController(PetProfileService petProfileService) {
        this.petProfileService = petProfileService;
    }

    @GetMapping("/{id}")
    public R<PetProfileVO> get(@PathVariable Long id,
                               @RequestParam("userId") Long userId,
                               @RequestHeader(value = "X-Internal-Token", required = false) String token) {
        if (internalToken != null && !internalToken.isBlank() && !internalToken.equals(token)) {
            return R.fail(403, "非法调用");
        }
        return petProfileService.detail(userId, id);
    }
}
