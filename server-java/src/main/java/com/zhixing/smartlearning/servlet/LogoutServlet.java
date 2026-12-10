package com.zhixing.smartlearning.servlet;

import com.zhixing.smartlearning.dto.MessageResponse;
import com.zhixing.smartlearning.model.CurrentAuth;
import com.zhixing.smartlearning.service.ServiceFactory;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * POST /api/v1/auth/logout（由 AuthFilter 完成身份认证）
 */
public class LogoutServlet extends BaseJsonServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        CurrentAuth current = (CurrentAuth) request.getAttribute(CurrentAuth.ATTRIBUTE);
        ServiceFactory.authService().logout(current.sessionId());
        writeJson(response, 200, new MessageResponse("退出登录成功"));
    }
}
