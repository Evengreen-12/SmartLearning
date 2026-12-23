package com.zhixing.smartlearning.live.controller;

import com.zhixing.smartlearning.live.common.ApiException;
import com.zhixing.smartlearning.live.dto.LiveCohostResponse;
import com.zhixing.smartlearning.live.security.AuthContext;
import com.zhixing.smartlearning.live.security.AuthUser;
import com.zhixing.smartlearning.live.service.LiveCohostService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 直播连麦接口（前缀 /api/v1/live/rooms/{roomId}/cohost）：
 * - POST   /apply              学生申请连麦（幂等）
 * - GET    /                  连麦列表（教师：待审批+已接通；学生：自己的记录）
 * - POST   /{requestId}/approve 教师同意
 * - POST   /{requestId}/reject  教师拒绝
 * - POST   /{requestId}/end     结束连麦（教师或本人）
 */
@RestController
@RequestMapping("/api/v1/live/rooms/{roomId}/cohost")
@RequiredArgsConstructor
public class LiveCohostController {

    private final LiveCohostService liveCohostService;

    @PostMapping("/apply")
    public LiveCohostResponse apply(
            @PathVariable String roomId,
            HttpServletRequest httpRequest
    ) {
        return liveCohostService.apply(currentUser(httpRequest), roomId);
    }

    @GetMapping
    public List<LiveCohostResponse> list(
            @PathVariable String roomId,
            HttpServletRequest httpRequest
    ) {
        return liveCohostService.list(currentUser(httpRequest), roomId);
    }

    @PostMapping("/{requestId}/approve")
    public LiveCohostResponse approve(
            @PathVariable String roomId,
            @PathVariable Long requestId,
            HttpServletRequest httpRequest
    ) {
        return liveCohostService.approve(currentUser(httpRequest), roomId, requestId);
    }

    @PostMapping("/{requestId}/reject")
    public LiveCohostResponse reject(
            @PathVariable String roomId,
            @PathVariable Long requestId,
            HttpServletRequest httpRequest
    ) {
        return liveCohostService.reject(currentUser(httpRequest), roomId, requestId);
    }

    @PostMapping("/{requestId}/end")
    public LiveCohostResponse end(
            @PathVariable String roomId,
            @PathVariable Long requestId,
            HttpServletRequest httpRequest
    ) {
        return liveCohostService.end(currentUser(httpRequest), roomId, requestId);
    }

    private AuthUser currentUser(HttpServletRequest request) {
        Object attr = request.getAttribute(AuthContext.ATTR_USER);
        if (attr instanceof AuthUser user) {
            return user;
        }
        throw ApiException.unauthorized(40101, "请先登录");
    }
}
