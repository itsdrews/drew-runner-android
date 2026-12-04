package com.runner.training.api;

import com.runner.training.application.dto.AuthResponse;
import com.runner.training.application.dto.LoginInput;
import com.runner.training.application.dto.UserInput;
import com.runner.training.application.service.AuthService;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.stereotype.Controller;

@Controller
public class UserController {

    private final AuthService authService;

    public UserController(AuthService authService) {
        this.authService = authService;
    }

    @MutationMapping
    public AuthResponse register(@Argument UserInput input) {
        return authService.register(input);
    }

    @MutationMapping
    public AuthResponse login(@Argument LoginInput input) {
        return authService.authenticate(input);
    }
}
