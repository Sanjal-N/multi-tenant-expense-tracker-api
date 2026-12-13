package com.expensetracker.service;

import com.expensetracker.dto.category.CategoryRequest;
import com.expensetracker.dto.category.CategoryResponse;
import com.expensetracker.entity.Category;
import com.expensetracker.entity.User;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.BudgetRepository;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.ExpenseRepository;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.security.CurrentUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CategoryService {

    /** Categories created for every new account (name -> description). */
    public static final Map<String, String> DEFAULT_CATEGORIES;
    private static final List<String> ORDERED_DEFAULTS;

    static {
        Map<String, String> defaults = new LinkedHashMap<>();
        defaults.put("Food & Dining", "Groceries, restaurants and coffee");
        defaults.put("Transportation", "Fuel, public transit and ride sharing");
        defaults.put("Utilities", "Electricity, water, internet and phone");
        defaults.put("Cloud Hosting", "Servers, SaaS tools and cloud infrastructure");
        defaults.put("Entertainment", "Movies, games and streaming");
        defaults.put("Healthcare", "Medical, pharmacy and insurance");
        defaults.put("Shopping", "Clothing, electronics and household items");
        defaults.put("Other", "Everything else");
        DEFAULT_CATEGORIES = Map.copyOf(defaults);
        ORDERED_DEFAULTS = List.copyOf(defaults.keySet());
    }

    private final CategoryRepository categoryRepository;
    private final ExpenseRepository expenseRepository;
    private final BudgetRepository budgetRepository;
    private final UserRepository userRepository;
    private final CurrentUserProvider currentUserProvider;

    @Transactional
    public void seedDefaultCategories(User user) {
        List<Category> categories = ORDERED_DEFAULTS.stream()
                .map(name -> Category.builder()
                        .user(user)
                        .name(name)
                        .description(DEFAULT_CATEGORIES.get(name))
                        .defaultCategory(true)
                        .build())
                .toList();
        categoryRepository.saveAll(categories);
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> findAll() {
        return categoryRepository.findAllByUserIdOrderByNameAsc(currentUserProvider.getCurrentUserId())
                .stream().map(CategoryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse findById(Long id) {
        return CategoryResponse.from(getOwnedCategory(id, currentUserProvider.getCurrentUserId()));
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        Long userId = currentUserProvider.getCurrentUserId();
        String name = request.name().trim();
        if (categoryRepository.existsByUserIdAndNameIgnoreCase(userId, name)) {
            throw new ConflictException("Category '" + name + "' already exists");
        }
        Category category = Category.builder()
                .user(userRepository.getReferenceById(userId))
                .name(name)
                .description(request.description())
                .defaultCategory(false)
                .build();
        return CategoryResponse.from(categoryRepository.save(category));
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Long userId = currentUserProvider.getCurrentUserId();
        Category category = getOwnedCategory(id, userId);
        String name = request.name().trim();
        if (categoryRepository.existsByUserIdAndNameIgnoreCaseAndIdNot(userId, name, id)) {
            throw new ConflictException("Category '" + name + "' already exists");
        }
        category.setName(name);
        category.setDescription(request.description());
        return CategoryResponse.from(category);
    }

    @Transactional
    public void delete(Long id) {
        Long userId = currentUserProvider.getCurrentUserId();
        Category category = getOwnedCategory(id, userId);
        if (expenseRepository.existsByCategoryIdAndUserId(id, userId)) {
            throw new ConflictException("Category is used by existing expenses; reassign or delete them first");
        }
        budgetRepository.deleteAllByCategoryIdAndUserId(id, userId);
        categoryRepository.delete(category);
    }

    /**
     * Loads a category only if it belongs to the given user. Categories owned by other tenants
     * are reported as "not found" so their existence is never leaked.
     */
    @Transactional(readOnly = true)
    public Category getOwnedCategory(Long id, Long userId) {
        return categoryRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> ResourceNotFoundException.of("Category", id));
    }
}
