package com.runner.training.application.service;

import com.runner.training.application.dto.AuthResponse;
import com.runner.training.application.dto.LoginInput;
import com.runner.training.application.dto.UserInput;
import com.runner.training.application.exception.BusinessRuleException;
import com.runner.training.application.exception.UnauthorizedException;
import com.runner.training.domain.model.User;
import com.runner.training.domain.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.regex.Pattern;

@Service
public class AuthService {

    static final String INVALID_CREDENTIALS = "E-mail ou senha inválidos.";
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    @Transactional
    public AuthResponse register(UserInput input) {
        String name = input.name() == null ? "" : input.name().trim();
        String email = normalize(input.email());

        if (name.length() < 3) {
            throw new BusinessRuleException("O nome precisa ter pelo menos 3 caracteres.");
        }
        if (!EMAIL.matcher(email).matches()) {
            throw new BusinessRuleException("Informe um e-mail válido.");
        }
        if (input.password() == null || input.password().length() < 6) {
            throw new BusinessRuleException("A senha precisa ter pelo menos 6 caracteres.");
        }
        if (userRepository.findByEmail(email).isPresent()) {
            throw new BusinessRuleException("Este e-mail já está cadastrado.");
        }

        User saved = userRepository.save(new User(name, email, passwordEncoder.encode(input.password())));
        return new AuthResponse(tokenService.generateToken(saved), saved);
    }

    public AuthResponse authenticate(LoginInput input) {
        // Mesma mensagem para e-mail inexistente e senha errada, para não revelar quais e-mails existem.
        User user = userRepository.findByEmail(normalize(input.email()))
                .orElseThrow(() -> new UnauthorizedException(INVALID_CREDENTIALS));

        if (input.password() == null || !passwordEncoder.matches(input.password(), user.getPassword())) {
            throw new UnauthorizedException(INVALID_CREDENTIALS);
        }

        return new AuthResponse(tokenService.generateToken(user), user);
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim();
    }
}
