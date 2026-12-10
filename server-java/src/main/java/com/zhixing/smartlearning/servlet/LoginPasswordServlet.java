package com.zhixing.smartlearning.servlet;

import com.zhixing.smartlearning.dto.TokenResponse;
import com.zhixing.smartlearning.dto.request.LoginPasswordRequest;
import com.zhixing.smartlearning.service.ServiceFactory;
import com.zhixing.smartlearning.util.Validators;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * POST /api/v1/auth/login/password
 */
public class LoginPasswordServlet extends BaseJsonServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        LoginPasswordRequest payload = parseBody(request, LoginPasswordRequest.class);
        List<Validators.FieldError> errors = new ArrayList<>();
        String identifier = Validators.requiredText(payload.identifier(), "identifier", errors, 1, 255);
        String password = Validators.requiredText(payload.password(), "password", errors, 1, 128);
        Validators.throwIfAny(errors);

        TokenResponse tokens = ServiceFactory.authService().loginPassword(identifier, password);
        writeJson(response, 200, tokens);
    }
}
