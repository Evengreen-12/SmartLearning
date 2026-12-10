package com.zhixing.smartlearning.filter;

import com.zhixing.smartlearning.exception.ApiException;
import com.zhixing.smartlearning.dto.ErrorResponse;
import com.zhixing.smartlearning.util.Json;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 统一异常处理：所有业务异常与未预期异常都转换为统一 JSON 响应。
 *
 * <p>绝不向客户端返回 Java 异常堆栈、SQL 错误详情、连接字符串或密钥。</p>
 */
public class ExceptionHandlingFilter implements Filter {

    private static final Logger LOG = Logger.getLogger(ExceptionHandlingFilter.class.getName());

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        try {
            chain.doFilter(request, response);
        } catch (ApiException e) {
            writeError(httpResponse, e.getHttpStatus(), e.getCode(), e.getMessage(), e.getDetail());
        } catch (Throwable e) {
            LOG.log(Level.WARNING, "未处理异常: {0}", e.getClass().getName());
            writeError(httpResponse, 500, 1000, "服务器内部错误", null);
        }
    }

    private void writeError(HttpServletResponse response, int status, int code,
                            String message, Object detail) throws IOException {
        if (response.isCommitted()) {
            return;
        }
        response.resetBuffer();
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(Json.write(new ErrorResponse(code, message, detail)));
    }
}
