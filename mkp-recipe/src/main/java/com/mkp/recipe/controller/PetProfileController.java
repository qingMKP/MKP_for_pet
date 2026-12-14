package com.mkp.recipe.controller;

import com.mkp.common.dto.PetProfileSaveDTO;
import com.mkp.common.dto.PetProfileVO;
import com.mkp.common.result.R;
import com.mkp.recipe.service.PetProfileService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 宠物档案：食谱与宠物服务共用的基础数据，只允许本人读写 */
@RestController
@RequestMapping("/api/pet-profile")
public class PetProfileController {

    private final PetProfileService petProfileService;

    public PetProfileController(PetProfileService petProfileService) {
        this.petProfileService = petProfileService;
    }

    private Long getUserId(HttpServletRequest request) {
        String header = request.getHeader("X-User-Id");
        if (header == null || header.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(header);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @GetMapping("/list")
    public R<List<PetProfileVO>> list(HttpServletRequest request) {
        return petProfileService.myProfiles(getUserId(request));
    }

    @GetMapping("/{id}")
    public R<PetProfileVO> detail(@PathVariable Long id, HttpServletRequest request) {
        return petProfileService.detail(getUserId(request), id);
    }

    @PostMapping
    public R<PetProfileVO> create(@RequestBody PetProfileSaveDTO dto, HttpServletRequest request) {
        return petProfileService.save(getUserId(request), null, dto);
    }

    @PutMapping("/{id}")
    public R<PetProfileVO> update(@PathVariable Long id, @RequestBody PetProfileSaveDTO dto,
                                  HttpServletRequest request) {
        return petProfileService.save(getUserId(request), id, dto);
    }

    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable Long id, HttpServletRequest request) {
        return petProfileService.remove(getUserId(request), id);
    }
}
