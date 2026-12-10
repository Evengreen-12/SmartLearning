package com.zhixing.smartlearning.servlet;

import com.zhixing.smartlearning.dto.MessageResponse;
import com.zhixing.smartlearning.dto.request.ResetPasswordRequest;
import com.zhixing.smartlearning.service.ServiceFactory;
import com.zhixing.smartlearning.util.Validators;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * POST /api/v1/auth/password/reset
 */
public class PasswordResetServlet extends BaseJsonServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        ResetPasswordRequest payload = parseBody(request, ResetPasswordRequest.class);
        List<Validators.FieldError> errors = new ArrayList<>();
        String email = Validators.email(payload.email(), "email", errors);
        String code = Validators.code6(payload.code(), "code", errors);
        String newPassword = Validators.password(
                payload.newPassword(), "new_password", errors, 8, 128);
        Validators.throwIfAny(errors);

        ServiceFactory.authService().resetPassword(email, code, newPassword);
        writeJson(response, 200, new MessageResponse("密码重置成功"));
    }
}
