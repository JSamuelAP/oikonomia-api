package dev.jsamuelap.oikonomiaapi.category.infrastructure.out.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import dev.jsamuelap.oikonomiaapi.category.domain.exception.CategoryAlreadyExistsException;
import dev.jsamuelap.oikonomiaapi.category.domain.model.Category;
import dev.jsamuelap.oikonomiaapi.category.domain.model.FlowType;
import dev.jsamuelap.oikonomiaapi.category.domain.port.in.CategoryDetail;
import dev.jsamuelap.oikonomiaapi.category.domain.port.out.CategoryRepositoryPort;
import dev.jsamuelap.oikonomiaapi.shared.persistence.ConstraintViolations;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class CategoryRepositoryAdapter implements CategoryRepositoryPort {
  private static final String UNIQUE_ACTIVE_INDEX = "idx_categories_unique_active";

  private final CategoryJpaRepository jpaRepository;
  private final CategoryPersistenceMapper mapper;

  @Override
  public List<Category> findByUser(UUID userId) {
    return jpaRepository.findByUserIdAndDeletedAtIsNull(userId).stream().map(mapper::toDomain).toList();
  }

  @Override
  public Optional<CategoryDetail> findDetailByIdAndUser(UUID id, UUID userId) {
    return jpaRepository.findByIdAndUserIdAndDeletedAtIsNull(id, userId).map(mapper::toDetail);
  }

  @Override
  public List<Category> findByIdsAndUser(Set<UUID> categoryIds, UUID userId) {
    return jpaRepository.findByIdInAndUserId(categoryIds, userId).stream().map(mapper::toDomain).toList();
  }

  @Override
  public Category save(Category category) {
    CategoryJpaEntity entity = jpaRepository.findById(category.getId())
      .map(existing -> updateEntity(existing, category)).orElseGet(() -> mapper.toEntity(category));
    try {
      // Flush here: a concurrent duplicate must fail here, not at commit.
      return mapper.toDomain(jpaRepository.saveAndFlush(entity));
    } catch (DataIntegrityViolationException ex) {
      if (ConstraintViolations.isViolationOf(ex, UNIQUE_ACTIVE_INDEX)) {
        throw new CategoryAlreadyExistsException(category.getName(), category.getFlowType(), ex);
      }
      throw ex;
    }
  }

  @Override
  public boolean existsByNameAndFlowTypeAndUserId(String name, FlowType flowType, UUID userId) {
    return jpaRepository.existsByUserIdAndNameAndFlowTypeAndDeletedAtIsNull(userId, name, flowType);
  }

  @Override
  public Optional<Category> findByIdAndUser(UUID id, UUID userId) {
    return jpaRepository.findByIdAndUserIdAndDeletedAtIsNull(id, userId).map(mapper::toDomain);
  }

  private CategoryJpaEntity updateEntity(CategoryJpaEntity entity, Category category) {
    entity.setName(category.getName());
    entity.setFlowType(category.getFlowType());
    entity.setDeletedAt(category.getDeletedAt());
    return entity;
  }
}
