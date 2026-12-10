package com.zhixing.smartlearning.servlet;

import com.zhixing.smartlearning.dto.ErrorResponse;

import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 容器级错误（404 / 405 / 500）统一输出 JSON，避免返回 Tomcat HTML 错误页。
 */
public class ErrorPageServlet extends HttpServlet {

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        Object attribute = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int status = attribute instanceof Integer value ? value : 500;
        String message = switch (status) {
            case 404 -> "请求的资源不存在";
            case 405 -> "请求方法不允许";
            default -> "服务器内部错误";
        };
        int code = status == 500 ? 1000 : status;

        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(com.zhixing.smartlearning.util.Json.write(
                new ErrorResponse(code, message, null)));
    }
}
