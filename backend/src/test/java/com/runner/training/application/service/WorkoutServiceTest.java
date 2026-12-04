package com.runner.training.application.service;

import com.runner.training.application.dto.WorkoutInput;
import com.runner.training.application.exception.NotFoundException;
import com.runner.training.application.exception.UnauthorizedException;
import com.runner.training.domain.model.User;
import com.runner.training.domain.model.Workout;
import com.runner.training.domain.repository.UserRepository;
import com.runner.training.domain.repository.WorkoutRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkoutServiceTest {

    @Mock
    private WorkoutRepository repository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private WorkoutService service;

    private final User user = new User("Drew", "drew@example.com", "hash");

    private void loginAs(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Deve agendar um treino para o usuário logado")
    void shouldScheduleWorkout() {
        loginAs(user);
        WorkoutInput input = new WorkoutInput("Corrida Leve", LocalDateTime.now().plusDays(1), 5.0, 30);
        when(repository.save(any(Workout.class))).thenAnswer(inv -> inv.getArgument(0));

        Workout result = service.scheduleWorkout(input);

        assertThat(result.getTitle()).isEqualTo("Corrida Leve");
        assertThat(result.getUser()).isSameAs(user);
        verify(repository).save(any(Workout.class));
    }

    @Test
    @DisplayName("Usuário anônimo recebe UnauthorizedException")
    void anonymousShouldBeUnauthorized() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));

        assertThrows(UnauthorizedException.class, () -> service.findAll());
    }

    @Test
    @DisplayName("Editar um treino de outro usuário dá NotFoundException")
    void updateOfOtherUsersWorkoutIsNotFound() {
        loginAs(user);
        when(repository.findByIdAndUser(42L, user)).thenReturn(Optional.empty());

        WorkoutInput input = new WorkoutInput("X", LocalDateTime.now().plusDays(1), 5.0, 30);
        assertThrows(NotFoundException.class, () -> service.updateWorkout(42L, input));
    }

    @Test
    @DisplayName("Editar para uma data passada é rejeitado (B3)")
    void updateToPastDateIsRejected() {
        loginAs(user);
        Workout existing = new Workout("Longo", LocalDateTime.now().plusDays(2), 15.0, 90, user);
        when(repository.findByIdAndUser(1L, user)).thenReturn(Optional.of(existing));

        WorkoutInput input = new WorkoutInput("Longo", LocalDateTime.now().minusDays(1), 15.0, 90);
        assertThrows(IllegalArgumentException.class, () -> service.updateWorkout(1L, input));
    }
}
