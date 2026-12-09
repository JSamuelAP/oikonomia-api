package dev.jsamuelap.oikonomiaapi.category.application.service;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.jsamuelap.oikonomiaapi.category.domain.exception.CategoryAlreadyExistsException;
import dev.jsamuelap.oikonomiaapi.category.domain.exception.CategoryNotFoundException;
import dev.jsamuelap.oikonomiaapi.category.domain.model.Category;
import dev.jsamuelap.oikonomiaapi.category.domain.model.FlowType;
import dev.jsamuelap.oikonomiaapi.category.domain.port.in.CategoryDetail;
import dev.jsamuelap.oikonomiaapi.category.domain.port.in.CategoryView;
import dev.jsamuelap.oikonomiaapi.category.domain.port.in.CreateCategoryCommand;
import dev.jsamuelap.oikonomiaapi.category.domain.port.in.CreateCategoryUseCase;
import dev.jsamuelap.oikonomiaapi.category.domain.port.in.DeleteCategoryUseCase;
import dev.jsamuelap.oikonomiaapi.category.domain.port.in.GetCategoriesByIdsUseCase;
import dev.jsamuelap.oikonomiaapi.category.domain.port.in.GetCategoryUseCase;
import dev.jsamuelap.oikonomiaapi.category.domain.port.in.ListCategoriesUseCase;
import dev.jsamuelap.oikonomiaapi.category.domain.port.in.UpdateCategoryCommand;
import dev.jsamuelap.oikonomiaapi.category.domain.port.in.UpdateCategoryUseCase;
import dev.jsamuelap.oikonomiaapi.category.domain.port.out.CategoryRepositoryPort;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CategoryService
  implements
    ListCategoriesUseCase,
    GetCategoryUseCase,
    GetCategoriesByIdsUseCase,
    CreateCategoryUseCase,
    UpdateCategoryUseCase,
    DeleteCategoryUseCase {
  private final CategoryRepositoryPort categoryRepository;

  @Override
  @Transactional(readOnly = true)
  public List<Category> getAll(UUID userId) {
    return categoryRepository.findByUser(userId);
  }

  @Override
  @Transactional(readOnly = true)
  public CategoryDetail getById(UUID categoryId, UUID userId) {
    return categoryRepository.findDetailByIdAndUser(categoryId, userId)
      .orElseThrow(() -> new CategoryNotFoundException(categoryId));
  }

  @Override
  @Transactional(readOnly = true)
  public List<CategoryView> getByIds(Set<UUID> categoryIds, UUID userId) {
    return categoryRepository.findByIdsAndUser(categoryIds, userId).stream()
      .map(c -> new CategoryView(c.getId(), c.getName(), c.getFlowType().name(), c.isDeleted())).toList();
  }

  @Override
  @Transactional
  public UUID createCategory(CreateCategoryCommand command) {
    validateNameIsAvailable(command.name(), command.flowType(), command.userId());
    Category category = Category.create(command.userId(), command.name(), command.flowType());
    Category saved = categoryRepository.save(category);
    return saved.getId();
  }

  @Override
  @Transactional
  public void update(UpdateCategoryCommand command) {
    Category category = categoryRepository.findByIdAndUser(command.id(), command.userId()).filter(c -> !c.isDeleted())
      .orElseThrow(() -> new CategoryNotFoundException(command.id()));
    // Same name: skip the check, otherwise the category would collide with itself.
    if (!command.name().equals(category.getName())) {
      validateNameIsAvailable(command.name(), category.getFlowType(), command.userId());
    }
    category.rename(command.name());
    categoryRepository.save(category);
  }

  @Override
  @Transactional
  public void deleteById(UUID id, UUID userId) {
    Category category = categoryRepository.findByIdAndUser(id, userId)
      .orElseThrow(() -> new CategoryNotFoundException(id));
    if (!category.isDeleted()) {
      category.delete();
      categoryRepository.save(category);
    }
  }

  private void validateNameIsAvailable(String name, FlowType flowType, UUID userId) {
    if (categoryRepository.existsByNameAndFlowTypeAndUserId(name, flowType, userId)) {
      String flowTypeLabel = flowType == FlowType.EXPENSE ? "gasto" : "ingreso";
      throw new CategoryAlreadyExistsException(name, flowTypeLabel);
    }
  }
}
