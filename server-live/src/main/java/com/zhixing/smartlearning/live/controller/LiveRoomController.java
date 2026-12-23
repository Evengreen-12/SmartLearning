package com.zhixing.smartlearning.live.controller;

import com.zhixing.smartlearning.live.common.ApiException;
import com.zhixing.smartlearning.live.dto.CreateLiveRoomRequest;
import com.zhixing.smartlearning.live.dto.LiveMessageResponse;
import com.zhixing.smartlearning.live.dto.LiveRoomResponse;
import com.zhixing.smartlearning.live.dto.SendLiveMessageRequest;
import com.zhixing.smartlearning.live.dto.ZegoTokenResponse;
import com.zhixing.smartlearning.live.security.AuthContext;
import com.zhixing.smartlearning.live.security.AuthUser;
import com.zhixing.smartlearning.live.service.LiveMessageService;
import com.zhixing.smartlearning.live.service.LiveRoomService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 直播接口（统一前缀 /api/v1/live）：
 * - GET  /rooms                  直播间列表（教师：自己创建；学生：已订阅课程）
 * - POST /rooms                  创建直播间（教师）
 * - GET  /rooms/{roomId}         获取直播间信息（课程权限校验）
 * - POST /rooms/{roomId}/start   教师开播（status 0 -> 1，记录 start_time）
 * - POST /rooms/{roomId}/end     教师结束直播（status 1 -> 2，记录 end_time）
 * - POST /rooms/{roomId}/token   生成 ZEGO Token04（教师推流 / 学生拉流）
 */
@RestController
@RequestMapping("/api/v1/live/rooms")
@RequiredArgsConstructor
public class LiveRoomController {

    private final LiveRoomService liveRoomService;
    private final LiveMessageService liveMessageService;
    private final com.zhixing.smartlearning.live.ws.LiveWebSocketHandler liveWebSocketHandler;

    /** 直播间在线学生数（按 WebSocket 在线连接中的学生去重，教师不计入）。 */
    @GetMapping("/{roomId}/online")
    public java.util.Map<String, Object> online(
            @PathVariable String roomId,
            HttpServletRequest httpRequest
    ) {
        // 复用权限校验：无权限用户直接 403
        liveRoomService.getRoom(currentUser(httpRequest), roomId);
        int online = liveWebSocketHandler.studentOnlineCount(roomId);
        java.util.Map<String, Object> payload = new java.util.LinkedHashMap<>();
        payload.put("type", "ONLINE");
        payload.put("roomId", roomId);
        payload.put("online", online);
        return payload;
    }

    /** 历史弹幕查询（增量 afterId 可选）。 */
    @GetMapping("/{roomId}/messages")
    public List<LiveMessageResponse> listMessages(
            @PathVariable String roomId,
            @RequestParam(required = false) Long afterId,
            @RequestParam(defaultValue = "100") int limit,
            HttpServletRequest httpRequest
    ) {
        return liveMessageService.listMessages(currentUser(httpRequest), roomId, afterId, limit);
    }

    /** 发送弹幕（落库后通过 WebSocket 广播给同房间所有在线用户）。 */
    @PostMapping("/{roomId}/messages")
    public LiveMessageResponse sendMessage(
            @PathVariable String roomId,
            @Valid @RequestBody SendLiveMessageRequest request,
            HttpServletRequest httpRequest
    ) {
        return liveMessageService.sendMessage(currentUser(httpRequest), roomId, request.content());
    }

    @GetMapping
    public List<LiveRoomResponse> listRooms(
            @RequestParam(required = false) String courseId,
            HttpServletRequest httpRequest
    ) {
        return liveRoomService.listRooms(currentUser(httpRequest), courseId);
    }

    @PostMapping
    public LiveRoomResponse createRoom(
            @Valid @RequestBody CreateLiveRoomRequest request,
            HttpServletRequest httpRequest
    ) {
        return liveRoomService.createRoom(currentUser(httpRequest), request);
    }

    @GetMapping("/{roomId}")
    public LiveRoomResponse getRoom(
            @PathVariable String roomId,
            HttpServletRequest httpRequest
    ) {
        return liveRoomService.getRoom(currentUser(httpRequest), roomId);
    }

    @PostMapping("/{roomId}/start")
    public LiveRoomResponse startRoom(
            @PathVariable String roomId,
            HttpServletRequest httpRequest
    ) {
        return liveRoomService.startRoom(currentUser(httpRequest), roomId);
    }

    @PostMapping("/{roomId}/end")
    public LiveRoomResponse endRoom(
            @PathVariable String roomId,
            HttpServletRequest httpRequest
    ) {
        return liveRoomService.endRoom(currentUser(httpRequest), roomId);
    }

    @PostMapping("/{roomId}/token")
    public ZegoTokenResponse generateToken(
            @PathVariable String roomId,
            @RequestParam(required = false) String streamId,
            HttpServletRequest httpRequest
    ) {
        return liveRoomService.generateToken(currentUser(httpRequest), roomId, streamId);
    }

    private AuthUser currentUser(HttpServletRequest request) {
        Object attr = request.getAttribute(AuthContext.ATTR_USER);
        if (attr instanceof AuthUser user) {
            return user;
        }
        throw ApiException.unauthorized(40101, "请先登录");
    }
}
