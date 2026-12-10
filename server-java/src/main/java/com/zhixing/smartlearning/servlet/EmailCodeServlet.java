package com.zhixing.smartlearning.servlet;

import com.zhixing.smartlearning.config.AppConfig;
import com.zhixing.smartlearning.dto.EmailCodeResponse;
import com.zhixing.smartlearning.dto.request.EmailCodeRequest;
import com.zhixing.smartlearning.service.ServiceFactory;
import com.zhixing.smartlearning.util.IpUtil;
import com.zhixing.smartlearning.util.Validators;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * POST /api/v1/auth/email-codes
 */
public class EmailCodeServlet extends BaseJsonServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        EmailCodeRequest payload = parseBody(request, EmailCodeRequest.class);
        List<Validators.FieldError> errors = new ArrayList<>();
        String email = Validators.email(payload.email(), "email", errors);
        String purpose = Validators.purpose(payload.purpose(), "purpose", errors);
        Validators.throwIfAny(errors);

        ServiceFactory.verificationService().sendCode(email, purpose, IpUtil.clientIp(request));

        AppConfig config = AppConfig.get();
        writeJson(response, 200, new EmailCodeResponse(
                "如果该邮箱符合发送条件，验证码将发送至邮箱",
                config.otpExpireSeconds(),
                config.otpResendIntervalSeconds()));
    }
}
