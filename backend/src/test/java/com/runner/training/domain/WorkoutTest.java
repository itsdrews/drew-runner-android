package com.runner.training.domain;

import com.runner.training.domain.model.User;
import com.runner.training.domain.model.Workout;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WorkoutTest {

    private final User user = new User("Drew", "drew@example.com", "hash");
    private final LocalDateTime tomorrow = LocalDateTime.now().plusDays(1);

    @Test
    @DisplayName("Deve criar um treino com dados válidos")
    void shouldCreateValidWorkout() {
        Workout workout = new Workout("Longo de Domingo", tomorrow, 15.0, 60, user);

        assertThat(workout.getTitle()).isEqualTo("Longo de Domingo");
        assertThat(workout.getDistanceInKm()).isEqualTo(15.0);
        assertThat(workout.getUser()).isSameAs(user);
    }

    @Test
    @DisplayName("Não deve agendar um treino com distância negativa")
    void shouldNotCreateWorkoutWithNegativeDistance() {
        assertThrows(IllegalArgumentException.class,
                () -> new Workout("Treino de Tiro", tomorrow, -5.0, 60, user));
    }

    @Test
    @DisplayName("Não deve agendar um treino no passado")
    void shouldNotCreateWorkoutInThePast() {
        assertThrows(IllegalArgumentException.class,
                () -> new Workout("Regenerativo", LocalDateTime.now().minusHours(1), 5.0, 30, user));
    }

    @Test
    @DisplayName("update() aplica as mesmas validações do construtor")
    void updateShouldValidate() {
        Workout workout = new Workout("Intervalado", tomorrow, 8.0, 45, user);

        assertThrows(IllegalArgumentException.class,
                () -> workout.update("Intervalado", LocalDateTime.now().minusDays(1), 8.0, 45));
        assertThrows(IllegalArgumentException.class,
                () -> workout.update("Intervalado", tomorrow, 0.0, 45));
        assertThrows(IllegalArgumentException.class,
                () -> workout.update("Intervalado", tomorrow, 8.0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> workout.update("  ", tomorrow, 8.0, 45));

        workout.update("Fartlek", tomorrow.plusDays(1), 10.0, 50);
        assertThat(workout.getTitle()).isEqualTo("Fartlek");
        assertThat(workout.getDistanceInKm()).isEqualTo(10.0);
        assertThat(workout.getDurationInMinutes()).isEqualTo(50);
    }
}
