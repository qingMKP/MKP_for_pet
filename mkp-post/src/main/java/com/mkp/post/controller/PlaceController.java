package com.mkp.post.controller;

import com.mkp.common.dto.PlaceReportDTO;
import com.mkp.common.dto.PlaceSaveDTO;
import com.mkp.common.result.R;
import com.mkp.post.service.PlaceService;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;

@RestController
@RequestMapping("/api/place")
public class PlaceController {

    private final PlaceService placeService;

    public PlaceController(PlaceService placeService) {
        this.placeService = placeService;
    }

    private Long getUserId(HttpServletRequest request) {
        String header = request.getHeader("X-User-Id");
        return header != null ? Long.parseLong(header) : null;
    }

    @GetMapping("/list")
    public R<?> list(@RequestParam(required = false) String category,
                     @RequestParam(required = false) String city,
                     @RequestParam(required = false) String keyword,
                     @RequestParam(required = false) BigDecimal lng,
                     @RequestParam(required = false) BigDecimal lat,
                     @RequestParam(defaultValue = "") String sort,
                     @RequestParam(defaultValue = "1") Integer page,
                     @RequestParam(defaultValue = "20") Integer size,
                     HttpServletRequest request) {
        return placeService.list(category, city, keyword, lng, lat, sort, page, size, getUserId(request));
    }

    @GetMapping("/meta")
    public R<?> meta() {
        return placeService.meta();
    }

    @GetMapping("/{id}")
    public R<?> detail(@PathVariable Long id, HttpServletRequest request) {
        return placeService.detail(id, getUserId(request));
    }

    @PostMapping
    public R<?> create(@RequestBody PlaceSaveDTO dto, HttpServletRequest request) {
        return placeService.create(getUserId(request), dto);
    }

    @PostMapping("/{id}/report")
    public R<?> report(@PathVariable Long id,
                       @RequestBody(required = false) PlaceReportDTO dto,
                       HttpServletRequest request) {
        return placeService.report(getUserId(request), id,
                dto == null ? null : dto.getReason(),
                dto == null ? null : dto.getDetail());
    }

    @PostMapping("/{id}/visit")
    public R<?> visit(@PathVariable Long id, HttpServletRequest request) {
        return placeService.visit(getUserId(request), id);
    }
}
