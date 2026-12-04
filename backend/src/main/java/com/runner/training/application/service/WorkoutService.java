package com.runner.training.application.service;

import com.runner.training.application.dto.WorkoutInput;
import com.runner.training.application.exception.NotFoundException;
import com.runner.training.application.exception.UnauthorizedException;
import com.runner.training.domain.model.User;
import com.runner.training.domain.model.Workout;
import com.runner.training.domain.repository.UserRepository;
import com.runner.training.domain.repository.WorkoutRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class WorkoutService {

    static final String SESSION_EXPIRED = "Sessão expirada. Faça login novamente.";
    static final String NOT_FOUND = "Treino não encontrado.";

    private final WorkoutRepository repository;
    private final UserRepository userRepository;

    public WorkoutService(WorkoutRepository repository, UserRepository userRepository) {
        this.repository = repository;
        this.userRepository = userRepository;
    }

    private User getAuthenticatedUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        // Sem token (ou token inválido/expirado) o Spring deixa um usuário anônimo no contexto.
        if (authentication == null
                || authentication instanceof AnonymousAuthenticationToken
                || !authentication.isAuthenticated()) {
            throw new UnauthorizedException(SESSION_EXPIRED);
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof User user) {
            return user;
        }

        String email;
        if (principal instanceof UserDetails userDetails) {
            email = userDetails.getUsername();
        } else if (principal instanceof String value) {
            email = value;
        } else {
            throw new UnauthorizedException(SESSION_EXPIRED);
        }

        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UnauthorizedException(SESSION_EXPIRED));
    }

    @Transactional
    public Workout scheduleWorkout(WorkoutInput input) {
        User currentUser = getAuthenticatedUser();
        Workout workout = new Workout(
                input.title(),
                input.dateTime(),
                input.distanceInKm(),
                input.durationInMinutes(),
                currentUser);
        return repository.save(workout);
    }

    public List<Workout> findAll() {
        return repository.findAllByUserOrderByDateTimeAsc(getAuthenticatedUser());
    }

    @Transactional
    public Workout updateWorkout(Long id, WorkoutInput input) {
        User user = getAuthenticatedUser();
        Workout workout = repository.findByIdAndUser(id, user)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND));

        // update() aplica as mesmas validações do construtor (B3).
        workout.update(input.title(), input.dateTime(), input.distanceInKm(), input.durationInMinutes());
        return repository.save(workout);
    }

    @Transactional
    public boolean deleteWorkout(Long id) {
        User user = getAuthenticatedUser();
        Workout workout = repository.findByIdAndUser(id, user)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND));
        repository.delete(workout);
        return true;
    }
}
