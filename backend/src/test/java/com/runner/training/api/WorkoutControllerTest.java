package com.runner.training.api;

import com.runner.training.api.error.GraphQlExceptionResolver;
import com.runner.training.application.dto.WorkoutInput;
import com.runner.training.application.exception.NotFoundException;
import com.runner.training.application.exception.UnauthorizedException;
import com.runner.training.application.service.WorkoutService;
import com.runner.training.domain.model.User;
import com.runner.training.domain.model.Workout;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.graphql.GraphQlTest;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@GraphQlTest(WorkoutController.class)
@Import(GraphQlExceptionResolver.class)
class WorkoutControllerTest {

    @Autowired
    private GraphQlTester graphQlTester;

    @MockitoBean
    private WorkoutService workoutService;

    private final User user = new User("Drew", "drew@example.com", "hash");

    @Test
    @DisplayName("Deve agendar um treino via Mutation GraphQL")
    void shouldScheduleWorkoutMutation() {
        Workout mockWorkout = new Workout("Treino de Teste", LocalDateTime.now().plusDays(1), 10.0, 60, user);
        when(workoutService.scheduleWorkout(any(WorkoutInput.class))).thenReturn(mockWorkout);

        graphQlTester.document("""
                    mutation {
                        scheduleWorkout(input: {
                            title: "Treino de Teste",
                            dateTime: "2030-01-30T10:00:00",
                            distanceInKm: 10.0,
                            durationInMinutes: 60
                        }) { id title distanceInKm }
                    }
                """)
                .execute()
                .path("scheduleWorkout.title").entity(String.class).isEqualTo("Treino de Teste")
                .path("scheduleWorkout.distanceInKm").entity(Double.class).isEqualTo(10.0);
    }

    @Test
    @DisplayName("Deve listar os treinos do usuário")
    void shouldReturnAllWorkouts() {
        Workout mockWorkout = new Workout("Longo", LocalDateTime.now().plusDays(1), 15.0, 90, user);
        when(workoutService.findAll()).thenReturn(List.of(mockWorkout));

        graphQlTester.document("query { workouts { title distanceInKm durationInMinutes } }")
                .execute()
                .path("workouts[0].title").entity(String.class).isEqualTo("Longo")
                .path("workouts[0].distanceInKm").entity(Double.class).isEqualTo(15.0);
    }

    @Test
    @DisplayName("Sessão expirada vira erro UNAUTHORIZED (B2)")
    void unauthorizedIsClassified() {
        when(workoutService.findAll()).thenThrow(new UnauthorizedException("Sessão expirada."));

        graphQlTester.document("query { workouts { id } }")
                .execute()
                .errors()
                .satisfy(errors -> {
                    assertThat(errors).hasSize(1);
                    assertThat(errors.get(0).getErrorType()).isEqualTo(ErrorType.UNAUTHORIZED);
                });
    }

    @Test
    @DisplayName("Dado inválido vira BAD_REQUEST e treino inexistente vira NOT_FOUND (B2)")
    void badRequestAndNotFoundAreClassified() {
        when(workoutService.updateWorkout(eq(1L), any()))
                .thenThrow(new IllegalArgumentException("A distância deve ser positiva."));
        when(workoutService.deleteWorkout(2L)).thenThrow(new NotFoundException("Treino não encontrado."));

        graphQlTester.document("""
                    mutation { updateWorkout(id: 1, input: {
                        title: "X", dateTime: "2030-01-30T10:00:00", distanceInKm: 0, durationInMinutes: 10
                    }) { id } }
                """)
                .execute()
                .errors()
                .satisfy(errors -> {
                    assertThat(errors.get(0).getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
                    assertThat(errors.get(0).getMessage()).isEqualTo("A distância deve ser positiva.");
                });

        graphQlTester.document("mutation { deleteWorkout(id: 2) }")
                .execute()
                .errors()
                .satisfy(errors -> assertThat(errors.get(0).getErrorType()).isEqualTo(ErrorType.NOT_FOUND));
    }
}
