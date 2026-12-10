package com.zhixing.smartlearning.servlet;

import com.zhixing.smartlearning.dto.TokenResponse;
import com.zhixing.smartlearning.dto.request.RefreshRequest;
import com.zhixing.smartlearning.service.ServiceFactory;
import com.zhixing.smartlearning.util.Validators;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * POST /api/v1/auth/refresh
 */
public class RefreshServlet extends BaseJsonServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        RefreshRequest payload = parseBody(request, RefreshRequest.class);
        List<Validators.FieldError> errors = new ArrayList<>();
        String refreshToken = Validators.requiredText(
                payload.refreshToken(), "refresh_token", errors, 1, 0);
        Validators.throwIfAny(errors);

        TokenResponse tokens = ServiceFactory.authService().refresh(refreshToken);
        writeJson(response, 200, tokens);
    }
}
