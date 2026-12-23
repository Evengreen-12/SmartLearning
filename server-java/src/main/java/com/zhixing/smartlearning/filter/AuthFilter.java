package com.zhixing.smartlearning.filter;

import com.zhixing.smartlearning.dao.AuthSessionDao;
import com.zhixing.smartlearning.dao.UserDao;
import com.zhixing.smartlearning.db.Tx;
import com.zhixing.smartlearning.exception.ApiException;
import com.zhixing.smartlearning.model.CurrentAuth;
import com.zhixing.smartlearning.model.User;
import com.zhixing.smartlearning.security.TokenService;
import com.zhixing.smartlearning.util.TimeUtil;
import io.jsonwebtoken.Claims;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import java.io.IOException;

/**
 * 受保护接口的 JWT 身份认证。
 *
 * <p>每次请求都校验：签名算法、签发者、用途、有效期、用户存在且启用、会话仍有效。</p>
 */
public class AuthFilter implements Filter {

    private static final String BEARER_PREFIX = "Bearer ";

    /** 无需登录即可访问的公开接口（认证入口与健康检查）。 */
    private static final java.util.Set<String> PUBLIC_PATHS = java.util.Set.of(
            "/api/v1/health",
            "/api/v1/health/db",
            "/api/v1/auth/email-codes",
            "/api/v1/auth/register",
            "/api/v1/auth/login/password",
            "/api/v1/auth/login/email-code",
            "/api/v1/auth/refresh",
            "/api/v1/auth/password/reset"
    );

    /** 需要免登录访问的路径前缀（课程封面为公开静态资源，不含敏感信息）。 */
    private static final String PUBLIC_COVER_PREFIX = "/api/v1/covers/";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;

        String path = httpRequest.getRequestURI().substring(httpRequest.getContextPath().length());
        if (PUBLIC_PATHS.contains(path) || path.startsWith(PUBLIC_COVER_PREFIX)
                || "OPTIONS".equalsIgnoreCase(httpRequest.getMethod())) {
            chain.doFilter(request, response);
            return;
        }

        String header = httpRequest.getHeader("Authorization");
        if (header == null || !header.regionMatches(true, 0, BEARER_PREFIX, 0,
                BEARER_PREFIX.length())) {
            throw ApiException.invalidToken();
        }
        String token = header.substring(BEARER_PREFIX.length()).strip();
        Claims claims = TokenService.decodeAccessToken(token);

        long userId;
        long sessionId;
        try {
            userId = Long.parseLong(claims.getSubject());
            sessionId = Long.parseLong(claims.get("sid", String.class));
        } catch (RuntimeException e) {
            throw ApiException.invalidToken();
        }

        User user = Tx.query(connection -> UserDao.findById(connection, userId));
        if (user == null) {
            throw ApiException.invalidToken();
        }
        if (!user.active()) {
            throw ApiException.accountDisabled();
        }

        boolean sessionActive = Tx.query(connection ->
                AuthSessionDao.isActive(connection, sessionId, TimeUtil.utcNow()));
        if (!sessionActive) {
            throw ApiException.tokenRevoked();
        }

        httpRequest.setAttribute(CurrentAuth.ATTRIBUTE, new CurrentAuth(user, sessionId));
        chain.doFilter(request, response);
    }
}
