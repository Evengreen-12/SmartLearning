package com.zhixing.smartlearning.servlet;

import com.zhixing.smartlearning.dto.TokenResponse;
import com.zhixing.smartlearning.dto.request.LoginEmailCodeRequest;
import com.zhixing.smartlearning.service.ServiceFactory;
import com.zhixing.smartlearning.util.Validators;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * POST /api/v1/auth/login/email-code
 */
public class LoginEmailCodeServlet extends BaseJsonServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        LoginEmailCodeRequest payload = parseBody(request, LoginEmailCodeRequest.class);
        List<Validators.FieldError> errors = new ArrayList<>();
        String email = Validators.email(payload.email(), "email", errors);
        String code = Validators.code6(payload.code(), "code", errors);
        Validators.throwIfAny(errors);

        TokenResponse tokens = ServiceFactory.authService().loginEmailCode(email, code);
        writeJson(response, 200, tokens);
    }
}
