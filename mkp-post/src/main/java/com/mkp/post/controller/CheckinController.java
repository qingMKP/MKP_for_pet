package com.mkp.post.controller;

import com.mkp.common.dto.CheckinDTO;
import com.mkp.common.result.R;
import com.mkp.post.service.CheckinService;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/checkin")
public class CheckinController {

    private final CheckinService checkinService;

    public CheckinController(CheckinService checkinService) {
        this.checkinService = checkinService;
    }

    private Long getUserId(HttpServletRequest request) {
        String header = request.getHeader("X-User-Id");
        return header != null ? Long.parseLong(header) : null;
    }

    @GetMapping("/challenges")
    public R<?> challenges(HttpServletRequest request) {
        return checkinService.listChallenges(getUserId(request));
    }

    @GetMapping("/overview")
    public R<?> overview(HttpServletRequest request) {
        return checkinService.overview(getUserId(request));
    }

    @PostMapping("/{id}/join")
    public R<?> join(@PathVariable Long id, HttpServletRequest request) {
        return checkinService.join(getUserId(request), id);
    }

    @PostMapping("/{id}")
    public R<?> checkin(@PathVariable Long id, @RequestBody(required = false) CheckinDTO dto,
                        HttpServletRequest request) {
        String content = dto == null ? null : dto.getContent();
        return checkinService.checkin(getUserId(request), id, content,
                dto == null ? null : dto.getImages());
    }

    @GetMapping("/{id}/rank")
    public R<?> rank(@PathVariable Long id, HttpServletRequest request) {
        return checkinService.rank(id, getUserId(request));
    }

    @GetMapping("/{id}/dates")
    public R<?> dates(@PathVariable Long id,
                      @RequestParam(defaultValue = "60") int limit,
                      HttpServletRequest request) {
        return checkinService.myDates(getUserId(request), id, limit);
    }
}
