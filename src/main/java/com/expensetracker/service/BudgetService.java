package com.expensetracker.service;

import com.expensetracker.dto.budget.BudgetRequest;
import com.expensetracker.dto.budget.BudgetResponse;
import com.expensetracker.dto.budget.BudgetSummaryResponse;
import com.expensetracker.dto.budget.BudgetSummaryResponse.CategoryBudgetSummary;
import com.expensetracker.entity.Budget;
import com.expensetracker.exception.ConflictException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.BudgetRepository;
import com.expensetracker.repository.ExpenseRepository;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.security.CurrentUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BudgetService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final BudgetRepository budgetRepository;
    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;
    private final CategoryService categoryService;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<BudgetResponse> findAll(YearMonth month) {
        Long userId = currentUserProvider.getCurrentUserId();
        List<Budget> budgets = month == null
                ? budgetRepository.findAllByUserIdOrderByBudgetMonthDesc(userId)
                : budgetRepository.findAllByUserIdAndBudgetMonth(userId, month.atDay(1));
        return budgets.stream().map(BudgetResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BudgetResponse findById(Long id) {
        return BudgetResponse.from(getOwnedBudget(id, currentUserProvider.getCurrentUserId()));
    }

    @Transactional
    public BudgetResponse create(BudgetRequest request) {
        Long userId = currentUserProvider.getCurrentUserId();
        LocalDate monthStart = request.month().atDay(1);
        if (budgetRepository.existsByUserIdAndCategoryIdAndBudgetMonth(userId, request.categoryId(), monthStart)) {
            throw new ConflictException("A budget for this category and month already exists");
        }
        Budget budget = Budget.builder()
                .user(userRepository.getReferenceById(userId))
                .category(categoryService.getOwnedCategory(request.categoryId(), userId))
                .budgetMonth(monthStart)
                .limitAmount(request.limitAmount())
                .build();
        return BudgetResponse.from(budgetRepository.save(budget));
    }

    @Transactional
    public BudgetResponse update(Long id, BudgetRequest request) {
        Long userId = currentUserProvider.getCurrentUserId();
        Budget budget = getOwnedBudget(id, userId);
        LocalDate monthStart = request.month().atDay(1);
        if (budgetRepository.existsByUserIdAndCategoryIdAndBudgetMonthAndIdNot(
                userId, request.categoryId(), monthStart, id)) {
            throw new ConflictException("A budget for this category and month already exists");
        }
        budget.setCategory(categoryService.getOwnedCategory(request.categoryId(), userId));
        budget.setBudgetMonth(monthStart);
        budget.setLimitAmount(request.limitAmount());
        return BudgetResponse.from(budget);
    }

    @Transactional
    public void delete(Long id) {
        budgetRepository.delete(getOwnedBudget(id, currentUserProvider.getCurrentUserId()));
    }

    /**
     * Computes spend vs. limit for every budget the current user defined in the given month
     * (defaults to the current month).
     */
    @Transactional(readOnly = true)
    public BudgetSummaryResponse getSummary(YearMonth requestedMonth) {
        Long userId = currentUserProvider.getCurrentUserId();
        YearMonth month = requestedMonth != null ? requestedMonth : YearMonth.now(clock);
        LocalDate start = month.atDay(1);
        LocalDate end = month.atEndOfMonth();

        List<Budget> budgets = budgetRepository.findAllByUserIdAndBudgetMonth(userId, start);
        Map<Long, BigDecimal> spentByCategory = expenseRepository.sumByCategoryBetween(userId, start, end)
                .stream()
                .collect(Collectors.toMap(ExpenseRepository.CategorySpend::getCategoryId,
                        ExpenseRepository.CategorySpend::getTotal, BigDecimal::add));

        List<CategoryBudgetSummary> lines = budgets.stream()
                .map(b -> summarize(b, spentByCategory.getOrDefault(b.getCategory().getId(), BigDecimal.ZERO)))
                .sorted(Comparator.comparing(CategoryBudgetSummary::categoryName))
                .toList();

        BigDecimal totalBudget = lines.stream().map(CategoryBudgetSummary::limitAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalSpent = lines.stream().map(CategoryBudgetSummary::spent)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new BudgetSummaryResponse(
                month,
                money(totalBudget),
                money(totalSpent),
                money(totalBudget.subtract(totalSpent)),
                percentage(totalSpent, totalBudget),
                lines);
    }

    private CategoryBudgetSummary summarize(Budget budget, BigDecimal spent) {
        BigDecimal limit = budget.getLimitAmount();
        return new CategoryBudgetSummary(
                budget.getId(),
                budget.getCategory().getId(),
                budget.getCategory().getName(),
                money(limit),
                money(spent),
                money(limit.subtract(spent)),
                percentage(spent, limit),
                spent.compareTo(limit) > 0);
    }

    /** Percentage of {@code limit} consumed by {@code spent}, rounded to 2 decimals. 0 when limit is 0. */
    static BigDecimal percentage(BigDecimal spent, BigDecimal limit) {
        if (limit == null || limit.signum() == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return spent.multiply(HUNDRED).divide(limit, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private Budget getOwnedBudget(Long id, Long userId) {
        return budgetRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> ResourceNotFoundException.of("Budget", id));
    }
}
