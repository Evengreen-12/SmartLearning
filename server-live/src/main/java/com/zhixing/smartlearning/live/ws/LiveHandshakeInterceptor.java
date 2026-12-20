package com.zhixing.smartlearning.live.ws;

import com.zhixing.smartlearning.live.common.ApiException;
import com.zhixing.smartlearning.live.entity.LiveRoom;
import com.zhixing.smartlearning.live.security.AuthUser;
import com.zhixing.smartlearning.live.security.LiveAuthService;
import com.zhixing.smartlearning.live.service.CoursePermissionService;
import com.zhixing.smartlearning.live.service.LiveRoomService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** WebSocket 握手鉴权：校验 JWT、会话有效性与直播间课程权限。 */
@Component
@RequiredArgsConstructor
public class LiveHandshakeInterceptor implements HandshakeInterceptor {

    private static final String PATH_PREFIX = "/ws/live/";
    private static final String BEARER_PREFIX = "Bearer ";

    private final LiveAuthService liveAuthService;
    private final LiveRoomService liveRoomService;
    private final CoursePermissionService coursePermissionService;

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes
    ) {
        try {
            URI uri = request.getURI();
            String path = uri.getPath();
            if (path == null || !path.startsWith(PATH_PREFIX)) {
                setStatus(response, 400);
                return false;
            }
            String roomId = path.substring(PATH_PREFIX.length());
            if (roomId.contains("/")) {
                roomId = roomId.substring(0, roomId.indexOf('/'));
            }
            roomId = URLDecoder.decode(roomId, StandardCharsets.UTF_8);

            String token = extractToken(request, uri);
            AuthUser user = liveAuthService.authenticate(token);
            LiveRoom room = liveRoomService.findRoomByRoomId(roomId);
            coursePermissionService.requireRoomAccess(user, room);

            attributes.put(LiveWebSocketHandler.ATTR_ROOM_ID, roomId);
            attributes.put(LiveWebSocketHandler.ATTR_USER, user);
            return true;
        } catch (ApiException e) {
            setStatus(response, e.getStatus().value());
            return false;
        } catch (Exception e) {
            setStatus(response, 401);
            return false;
        }
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Exception exception
    ) {
        // 握手完成无需处理
    }

    private String extractToken(ServerHttpRequest request, URI uri) {
        String header = request.getHeaders().getFirst("Authorization");
        if (header != null && header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            return header.substring(BEARER_PREFIX.length()).trim();
        }
        String query = uri.getQuery();
        if (query != null) {
            for (String part : query.split("&")) {
                if (part.startsWith("token=")) {
                    return URLDecoder.decode(part.substring("token=".length()), StandardCharsets.UTF_8);
                }
            }
        }
        return null;
    }

    private void setStatus(ServerHttpResponse response, int status) {
        if (response instanceof ServletServerHttpResponse servletResponse) {
            servletResponse.getServletResponse().setStatus(status);
        }
    }
}
