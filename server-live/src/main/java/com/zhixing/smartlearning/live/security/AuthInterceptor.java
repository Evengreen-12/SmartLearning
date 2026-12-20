package com.zhixing.smartlearning.live.security;

import com.zhixing.smartlearning.live.common.ApiException;
import com.zhixing.smartlearning.live.entity.AuthSessionEntity;
import com.zhixing.smartlearning.live.entity.UserEntity;
import com.zhixing.smartlearning.live.mapper.AuthSessionMapper;
import com.zhixing.smartlearning.live.mapper.UserMapper;
import com.zhixing.smartlearning.live.util.TimeUtil;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 直播接口身份认证：
 * 1) 解析并校验 Authorization: Bearer &lt;JWT&gt;；
 * 2) 校验用户存在且启用；
 * 3) 校验会话未被撤销且未过期（与认证后端 AuthFilter 保持一致）。
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenDecoder jwtTokenDecoder;
    private final UserMapper userMapper;
    private final AuthSessionMapper authSessionMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String header = request.getHeader("Authorization");
        if (header == null || !header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            throw ApiException.unauthorized(40101, "请先登录");
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        Claims claims = jwtTokenDecoder.decodeAccessToken(token);

        long userId;
        long sessionId;
        try {
            userId = Long.parseLong(claims.getSubject());
            sessionId = Long.parseLong(claims.get("sid", String.class));
        } catch (RuntimeException e) {
            throw ApiException.unauthorized(40102, "无效的登录凭证");
        }

        UserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw ApiException.unauthorized(40102, "无效的登录凭证");
        }
        if (!Boolean.TRUE.equals(user.getActive())) {
            throw ApiException.unauthorized(40106, "账号已被禁用");
        }

        AuthSessionEntity session = authSessionMapper.selectById(sessionId);
        if (session == null || session.getRevokedAt() != null
                || session.getExpiresAt() == null
                || !session.getExpiresAt().isAfter(TimeUtil.nowUtc())) {
            throw ApiException.unauthorized(40107, "登录会话已失效，请重新登录");
        }

        AuthUser authUser = new AuthUser(user.getId(), user.getUsername(), user.getDisplayName(), user.getRole());
        request.setAttribute(AuthContext.ATTR_USER, authUser);
        request.setAttribute(AuthContext.ATTR_SESSION_ID, sessionId);
        return true;
    }
}
