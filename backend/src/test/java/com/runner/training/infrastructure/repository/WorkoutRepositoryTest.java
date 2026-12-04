package com.runner.training.infrastructure.repository;

import com.runner.training.domain.model.User;
import com.runner.training.domain.model.Workout;
import com.runner.training.domain.repository.UserRepository;
import com.runner.training.domain.repository.WorkoutRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest // usa o H2 em memória de src/test/resources
class WorkoutRepositoryTest {

    @Autowired
    private WorkoutRepository repository;

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("Deve persistir um treino e gerar um ID")
    void shouldSaveWorkout() {
        User user = userRepository.save(new User("Drew", "drew@example.com", "hash"));
        Workout saved = repository.save(
                new Workout("Intervalado 5x1km", LocalDateTime.now().plusDays(1), 7.0, 45, user));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getTitle()).isEqualTo("Intervalado 5x1km");
    }

    @Test
    @DisplayName("Lista só os treinos do usuário, em ordem cronológica")
    void listsOnlyOwnWorkoutsInOrder() {
        User drew = userRepository.save(new User("Drew", "drew2@example.com", "hash"));
        User ana = userRepository.save(new User("Ana", "ana@example.com", "hash"));
        LocalDateTime base = LocalDateTime.now().plusDays(1);
        repository.save(new Workout("Depois", base.plusDays(3), 5.0, 30, drew));
        repository.save(new Workout("Antes", base, 5.0, 30, drew));
        repository.save(new Workout("Da Ana", base, 5.0, 30, ana));

        List<Workout> result = repository.findAllByUserOrderByDateTimeAsc(drew);

        assertThat(result).extracting(Workout::getTitle).containsExactly("Antes", "Depois");
    }
}
