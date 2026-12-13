package com.expensetracker.repository;

import com.expensetracker.entity.Expense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ExpenseRepository extends JpaRepository<Expense, Long>, JpaSpecificationExecutor<Expense> {

    Optional<Expense> findByIdAndUserId(Long id, Long userId);

    boolean existsByCategoryIdAndUserId(Long categoryId, Long userId);

    /**
     * Aggregated spend per category for one user inside a date range (inclusive).
     */
    @Query("""
            select e.category.id as categoryId, sum(e.amount) as total
            from Expense e
            where e.user.id = :userId
              and e.expenseDate between :start and :end
            group by e.category.id
            """)
    List<CategorySpend> sumByCategoryBetween(@Param("userId") Long userId,
                                             @Param("start") LocalDate start,
                                             @Param("end") LocalDate end);

    interface CategorySpend {
        Long getCategoryId();

        BigDecimal getTotal();
    }
}
