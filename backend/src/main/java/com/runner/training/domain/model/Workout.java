package com.runner.training.domain.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "workouts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Workout {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String title;
    private LocalDateTime dateTime;
    private Double distanceInKm;
    private Integer durationInMinutes;

    // Relacionamento com o Usuário
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id") // Nome da coluna no banco (FK)
    private User user;

    public Workout(String title, LocalDateTime dateTime, Double distanceInKm, Integer durationInMinutes, User user) {
        apply(title, dateTime, distanceInKm, durationInMinutes);
        this.user = user;
    }

    /** Edita o treino aplicando as mesmas regras da criação. */
    public void update(String title, LocalDateTime dateTime, Double distanceInKm, Integer durationInMinutes) {
        apply(title, dateTime, distanceInKm, durationInMinutes);
    }

    private void apply(String title, LocalDateTime dateTime, Double distanceInKm, Integer durationInMinutes) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("O título do treino é obrigatório.");
        }
        if (distanceInKm == null || distanceInKm <= 0) {
            throw new IllegalArgumentException("A distância deve ser positiva.");
        }
        if (durationInMinutes == null || durationInMinutes <= 0) {
            throw new IllegalArgumentException("A duração deve ser positiva.");
        }
        if (dateTime == null || dateTime.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("A data do treino não pode ser no passado.");
        }
        this.title = title.trim();
        this.dateTime = dateTime;
        this.distanceInKm = distanceInKm;
        this.durationInMinutes = durationInMinutes;
    }
}
