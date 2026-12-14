package com.mkp.petservice.controller;

import com.mkp.common.dto.PetServiceAskDTO;
import com.mkp.common.result.R;
import com.mkp.petservice.service.PetAdviceService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/pet-service")
public class PetServiceController {

    private final PetAdviceService petAdviceService;

    public PetServiceController(PetAdviceService petAdviceService) {
        this.petAdviceService = petAdviceService;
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

    @PostMapping("/advice")
    public R<String> advice(@RequestBody PetServiceAskDTO dto, HttpServletRequest request) {
        try {
            return R.ok(petAdviceService.generateAdvice(getUserId(request), dto));
        } catch (Exception e) {
            return R.fail(e.getMessage());
        }
    }
}
