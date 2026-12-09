package dev.jsamuelap.oikonomiaapi.user.infrastructure.out.persistence.jpa;

import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import dev.jsamuelap.oikonomiaapi.shared.persistence.ConstraintViolations;
import dev.jsamuelap.oikonomiaapi.user.domain.exception.UserAlreadyExistsException;
import dev.jsamuelap.oikonomiaapi.user.domain.model.User;
import dev.jsamuelap.oikonomiaapi.user.domain.port.out.UserRepositoryPort;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class UserRepositoryAdapter implements UserRepositoryPort {
  private static final String UNIQUE_EMAIL_CONSTRAINT = "users_email_key";

  private final UserJpaRepository jpaRepository;
  private final UserPersistenceMapper mapper;

  @Override
  public Optional<User> findByEmail(String email) {
    return jpaRepository.findByEmail(email).map(mapper::toDomain);
  }

  @Override
  public Optional<User> findById(UUID id) {
    return jpaRepository.findById(id).map(mapper::toDomain);
  }

  @Override
  public User save(User user) {
    UserJpaEntity entity = jpaRepository.findById(user.getId()).map(existing -> updateEntity(existing, user))
      .orElseGet(() -> mapper.toEntity(user));

    try {
      // Flush here: a concurrent duplicate must fail here, not at commit.
      return mapper.toDomain(jpaRepository.saveAndFlush(entity));
    } catch (DataIntegrityViolationException ex) {
      if (ConstraintViolations.isViolationOf(ex, UNIQUE_EMAIL_CONSTRAINT)) {
        throw new UserAlreadyExistsException(ex);
      }
      throw ex;
    }
  }

  @Override
  public boolean existsByEmail(String email) {
    return jpaRepository.existsByEmail(email);
  }

  private UserJpaEntity updateEntity(UserJpaEntity entity, User user) {
    entity.setFirstName(user.getFirstName());
    entity.setLastName(user.getLastName());
    entity.setEmail(user.getEmail());
    entity.setPasswordHash(user.getPasswordHash());
    entity.setDeletedAt(user.getDeletedAt());
    return entity;
  }
}
