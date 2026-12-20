package com.zhixing.smartlearning.live.security;

import com.zhixing.smartlearning.live.common.ApiException;
import com.zhixing.smartlearning.live.entity.AuthSessionEntity;
import com.zhixing.smartlearning.live.entity.UserEntity;
import com.zhixing.smartlearning.live.mapper.AuthSessionMapper;
import com.zhixing.smartlearning.live.mapper.UserMapper;
import com.zhixing.smartlearning.live.util.TimeUtil;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** WebSocket 握手等场景复用认证后端 JWT + 会话有效性校验。 */
@Service
@RequiredArgsConstructor
public class LiveAuthService {

    private final JwtTokenDecoder jwtTokenDecoder;
    private final UserMapper userMapper;
    private final AuthSessionMapper authSessionMapper;

    public AuthUser authenticate(String token) {
        if (token == null || token.isBlank()) {
            throw ApiException.unauthorized(40101, "请先登录");
        }
        Claims claims = jwtTokenDecoder.decodeAccessToken(token.trim());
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
        return new AuthUser(user.getId(), user.getUsername(), user.getDisplayName(), user.getRole());
    }
}
