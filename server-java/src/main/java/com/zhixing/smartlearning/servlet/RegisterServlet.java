package com.zhixing.smartlearning.servlet;

import com.zhixing.smartlearning.dto.UserPublic;
import com.zhixing.smartlearning.dto.request.RegisterRequest;
import com.zhixing.smartlearning.service.ServiceFactory;
import com.zhixing.smartlearning.util.Validators;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * POST /api/v1/auth/register
 */
public class RegisterServlet extends BaseJsonServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        RegisterRequest payload = parseBody(request, RegisterRequest.class);
        List<Validators.FieldError> errors = new ArrayList<>();
        String username = Validators.username(payload.username(), "username", errors);
        String displayName = Validators.displayName(payload.displayName(), "display_name", errors);
        String email = Validators.email(payload.email(), "email", errors);
        String code = Validators.code6(payload.code(), "code", errors);
        String password = Validators.password(payload.password(), "password", errors, 8, 128);
        String role = Validators.role(payload.role(), "role", errors);
        Validators.throwIfAny(errors);

        UserPublic user = ServiceFactory.authService()
                .register(username, displayName, email, code, password, role);
        writeJson(response, 201, user);
    }
}
