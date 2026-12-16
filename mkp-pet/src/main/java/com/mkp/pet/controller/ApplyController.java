package com.mkp.pet.controller;

import com.mkp.common.dto.ApplySaveDTO;
import com.mkp.common.dto.ApplyVO;
import com.mkp.common.dto.FosterContactVO;
import com.mkp.common.dto.FosterContactSaveDTO;
import com.mkp.common.dto.TradeOrderVO;
import com.mkp.common.result.R;
import com.mkp.pet.service.ApplyService;
import com.mkp.pet.service.FosterContactService;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

@RestController
@RequestMapping("/api/apply")
public class ApplyController {

    private final ApplyService applyService;
    private final FosterContactService fosterContactService;

    public ApplyController(ApplyService applyService, FosterContactService fosterContactService) {
        this.applyService = applyService;
        this.fosterContactService = fosterContactService;
    }

    private Long getUserId(HttpServletRequest request) {
        String header = request.getHeader("X-User-Id");
        return header != null ? Long.parseLong(header) : null;
    }

    @PostMapping("/posting/{postingId}")
    public R<ApplyVO> apply(@PathVariable Long postingId, @RequestBody ApplySaveDTO dto,
                            HttpServletRequest request) {
        return applyService.apply(getUserId(request), postingId, dto);
    }

    @GetMapping("/received")
    public R<List<ApplyVO>> received(HttpServletRequest request) {
        return applyService.received(getUserId(request));
    }

    @GetMapping("/sent")
    public R<List<ApplyVO>> sent(HttpServletRequest request) {
        return applyService.sent(getUserId(request));
    }

    @PostMapping("/{id}/accept")
    public R<TradeOrderVO> accept(@PathVariable Long id, HttpServletRequest request) {
        return applyService.accept(getUserId(request), id);
    }

    @PostMapping("/{id}/reject")
    public R<Void> reject(@PathVariable Long id, HttpServletRequest request) {
        return applyService.reject(getUserId(request), id);
    }

    @PostMapping("/{id}/withdraw")
    public R<Void> withdraw(@PathVariable Long id, HttpServletRequest request) {
        return applyService.withdraw(getUserId(request), id);
    }

    /** 已保存的常用寄养信息列表（地址 / 电话 / 环境），用于申请表单里的「常用信息」选择列表 */
    @GetMapping("/contact")
    public R<List<FosterContactVO>> contacts(HttpServletRequest request) {
        return fosterContactService.listMine(getUserId(request));
    }

    /** 删除自己的一条常用寄养信息 */
    @DeleteMapping("/contact/{id}")
    public R<Void> deleteContact(@PathVariable Long id, HttpServletRequest request) {
        return fosterContactService.deleteMine(getUserId(request), id);
    }

    /** 手动新增常用寄养信息（同地址+电话已存在时覆盖环境说明/照片） */
    @PostMapping("/contact")
    public R<FosterContactVO> saveContact(@RequestBody FosterContactSaveDTO dto,
                                          HttpServletRequest request) {
        return fosterContactService.saveMine(getUserId(request), dto);
    }

    /** 手动编辑自己的一条常用寄养信息 */
    @PutMapping("/contact/{id}")
    public R<FosterContactVO> updateContact(@PathVariable Long id,
                                            @RequestBody FosterContactSaveDTO dto,
                                            HttpServletRequest request) {
        return fosterContactService.updateMine(getUserId(request), id, dto);
    }
}
