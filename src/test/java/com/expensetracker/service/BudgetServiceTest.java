package com.expensetracker.service;

import com.expensetracker.dto.budget.BudgetSummaryResponse;
import com.expensetracker.dto.budget.BudgetSummaryResponse.CategoryBudgetSummary;
import com.expensetracker.entity.Budget;
import com.expensetracker.entity.Category;
import com.expensetracker.repository.BudgetRepository;
import com.expensetracker.repository.ExpenseRepository;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.security.CurrentUserProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BudgetServiceTest {

    private static final Long USER_ID = 10L;
    private static final YearMonth DECEMBER = YearMonth.of(2026, 12);

    @Mock
    private BudgetRepository budgetRepository;
    @Mock
    private ExpenseRepository expenseRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CategoryService categoryService;
    @Mock
    private CurrentUserProvider currentUserProvider;

    private BudgetService budgetService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC);
        budgetService = new BudgetService(budgetRepository, expenseRepository, userRepository,
                categoryService, currentUserProvider, clock);
        lenient().when(currentUserProvider.getCurrentUserId()).thenReturn(USER_ID);
    }

    @Test
    void summaryCalculatesSpentRemainingAndPercentagePerCategoryAndTotals() {
        Budget food = budget(1L, category(100L, "Food"), "400.00");
        Budget cloud = budget(2L, category(200L, "Cloud Hosting"), "100.00");
        Budget fun = budget(3L, category(300L, "Entertainment"), "50.00");
        when(budgetRepository.findAllByUserIdAndBudgetMonth(USER_ID, DECEMBER.atDay(1)))
                .thenReturn(List.of(food, cloud, fun));
        when(expenseRepository.sumByCategoryBetween(USER_ID, DECEMBER.atDay(1), DECEMBER.atEndOfMonth()))
                .thenReturn(List.of(spend(100L, "100.00"), spend(200L, "125.50"), spend(999L, "70.00")));

        BudgetSummaryResponse summary = budgetService.getSummary(DECEMBER);

        assertThat(summary.month()).isEqualTo(DECEMBER);
        assertThat(summary.totalBudget()).isEqualByComparingTo("550.00");
        assertThat(summary.totalSpent()).isEqualByComparingTo("225.50");   // unbudgeted category 999 ignored
        assertThat(summary.totalRemaining()).isEqualByComparingTo("324.50");
        assertThat(summary.percentageUsed()).isEqualByComparingTo("41.00");

        // Lines are sorted by category name
        assertThat(summary.categories()).extracting(CategoryBudgetSummary::categoryName)
                .containsExactly("Cloud Hosting", "Entertainment", "Food");

        CategoryBudgetSummary cloudLine = summary.categories().get(0);
        assertThat(cloudLine.spent()).isEqualByComparingTo("125.50");
        assertThat(cloudLine.remaining()).isEqualByComparingTo("-25.50");
        assertThat(cloudLine.percentageUsed()).isEqualByComparingTo("125.50");
        assertThat(cloudLine.overBudget()).isTrue();

        CategoryBudgetSummary funLine = summary.categories().get(1);
        assertThat(funLine.spent()).isEqualByComparingTo("0.00");
        assertThat(funLine.remaining()).isEqualByComparingTo("50.00");
        assertThat(funLine.percentageUsed()).isEqualByComparingTo("0.00");
        assertThat(funLine.overBudget()).isFalse();

        CategoryBudgetSummary foodLine = summary.categories().get(2);
        assertThat(foodLine.percentageUsed()).isEqualByComparingTo("25.00");
        assertThat(foodLine.overBudget()).isFalse();
    }

    @Test
    void summaryDefaultsToCurrentMonthFromClock() {
        when(budgetRepository.findAllByUserIdAndBudgetMonth(USER_ID, LocalDate.of(2026, 12, 1))).thenReturn(List.of());
        when(expenseRepository.sumByCategoryBetween(USER_ID, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of());

        BudgetSummaryResponse summary = budgetService.getSummary(null);

        assertThat(summary.month()).isEqualTo(DECEMBER);
        assertThat(summary.totalBudget()).isEqualByComparingTo("0");
        assertThat(summary.percentageUsed()).isEqualByComparingTo("0");
        assertThat(summary.categories()).isEmpty();
    }

    @Test
    void spendingExactlyTheLimitIsNotOverBudget() {
        when(budgetRepository.findAllByUserIdAndBudgetMonth(USER_ID, DECEMBER.atDay(1)))
                .thenReturn(List.of(budget(1L, category(100L, "Food"), "200.00")));
        when(expenseRepository.sumByCategoryBetween(USER_ID, DECEMBER.atDay(1), DECEMBER.atEndOfMonth()))
                .thenReturn(List.of(spend(100L, "200.00")));

        CategoryBudgetSummary line = budgetService.getSummary(DECEMBER).categories().get(0);

        assertThat(line.percentageUsed()).isEqualByComparingTo("100.00");
        assertThat(line.remaining()).isEqualByComparingTo("0.00");
        assertThat(line.overBudget()).isFalse();
    }

    @Test
    void percentageRoundsHalfUpToTwoDecimals() {
        assertThat(BudgetService.percentage(new BigDecimal("1"), new BigDecimal("3"))).isEqualByComparingTo("33.33");
        assertThat(BudgetService.percentage(new BigDecimal("2"), new BigDecimal("3"))).isEqualByComparingTo("66.67");
        assertThat(BudgetService.percentage(new BigDecimal("5"), BigDecimal.ZERO)).isEqualByComparingTo("0.00");
    }

    private static Category category(Long id, String name) {
        return Category.builder().id(id).name(name).build();
    }

    private static Budget budget(Long id, Category category, String limit) {
        return Budget.builder().id(id).category(category).budgetMonth(DECEMBER.atDay(1))
                .limitAmount(new BigDecimal(limit)).build();
    }

    private static ExpenseRepository.CategorySpend spend(Long categoryId, String total) {
        return new ExpenseRepository.CategorySpend() {
            @Override
            public Long getCategoryId() {
                return categoryId;
            }

            @Override
            public BigDecimal getTotal() {
                return new BigDecimal(total);
            }
        };
    }
}
