package com.expensetracker.repository;

import com.expensetracker.entity.Budget;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    @EntityGraph(attributePaths = "category")
    List<Budget> findAllByUserIdOrderByBudgetMonthDesc(Long userId);

    @EntityGraph(attributePaths = "category")
    List<Budget> findAllByUserIdAndBudgetMonth(Long userId, LocalDate budgetMonth);

    @EntityGraph(attributePaths = "category")
    Optional<Budget> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndCategoryIdAndBudgetMonth(Long userId, Long categoryId, LocalDate budgetMonth);

    boolean existsByUserIdAndCategoryIdAndBudgetMonthAndIdNot(Long userId, Long categoryId, LocalDate budgetMonth, Long id);

    void deleteAllByCategoryIdAndUserId(Long categoryId, Long userId);
}
