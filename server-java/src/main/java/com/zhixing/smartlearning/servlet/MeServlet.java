package com.zhixing.smartlearning.servlet;

import com.zhixing.smartlearning.dto.UserPublic;
import com.zhixing.smartlearning.model.CurrentAuth;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * GET /api/v1/auth/me（由 AuthFilter 完成身份认证）
 */
public class MeServlet extends BaseJsonServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        CurrentAuth current = (CurrentAuth) request.getAttribute(CurrentAuth.ATTRIBUTE);
        writeJson(response, 200, UserPublic.from(current.user()));
    }
}
