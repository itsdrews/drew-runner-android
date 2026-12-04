package com.runner.training.application.service;

import com.runner.training.application.dto.AuthResponse;
import com.runner.training.application.dto.LoginInput;
import com.runner.training.application.dto.UserInput;
import com.runner.training.application.exception.BusinessRuleException;
import com.runner.training.application.exception.UnauthorizedException;
import com.runner.training.domain.model.User;
import com.runner.training.domain.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final TokenService tokenService = new TokenService("segredo-de-teste-0123456789", 7_200_000L);
    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(userRepository, encoder, tokenService);
    }

    @Test
    @DisplayName("Cadastro com e-mail repetido devolve erro claro (B5)")
    void duplicateEmailIsRejected() {
        when(userRepository.findByEmail("drew@example.com"))
                .thenReturn(Optional.of(new User("Drew", "drew@example.com", "x")));

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.register(new UserInput("Drew", "drew@example.com", "123456")));

        assertThat(ex.getMessage()).contains("já está cadastrado");
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Cadastro válido salva com senha cifrada e devolve token")
    void registerReturnsToken() {
        when(userRepository.findByEmail("ana@example.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthResponse response = service.register(new UserInput("Ana", "ana@example.com", "123456"));

        assertThat(response.token()).isNotBlank();
        assertThat(response.user().getPassword()).isNotEqualTo("123456");
        assertThat(tokenService.validateToken(response.token())).isEqualTo("ana@example.com");
    }

    @Test
    @DisplayName("Senha errada devolve UnauthorizedException")
    void wrongPasswordIsUnauthorized() {
        when(userRepository.findByEmail("drew@example.com"))
                .thenReturn(Optional.of(new User("Drew", "drew@example.com", encoder.encode("certa1"))));

        assertThrows(UnauthorizedException.class,
                () -> service.authenticate(new LoginInput("drew@example.com", "errada")));
    }

    @Test
    @DisplayName("E-mail inexistente devolve UnauthorizedException")
    void unknownEmailIsUnauthorized() {
        when(userRepository.findByEmail("ninguem@example.com")).thenReturn(Optional.empty());

        assertThrows(UnauthorizedException.class,
                () -> service.authenticate(new LoginInput("ninguem@example.com", "123456")));
    }
}
