package com.expensetracker.service;

import com.expensetracker.dto.common.PageResponse;
import com.expensetracker.dto.expense.ExpenseRequest;
import com.expensetracker.dto.expense.ExpenseResponse;
import com.expensetracker.entity.Expense;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.ExpenseRepository;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.security.CurrentUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static com.expensetracker.repository.ExpenseSpecifications.*;

@Service
@RequiredArgsConstructor
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;
    private final CategoryService categoryService;
    private final CurrentUserProvider currentUserProvider;

    @Transactional(readOnly = true)
    public PageResponse<ExpenseResponse> search(LocalDate from, LocalDate to, Long categoryId, Pageable pageable) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BadRequestException("'from' date must be on or before 'to' date");
        }
        Long userId = currentUserProvider.getCurrentUserId();
        Specification<Expense> spec = Specification.where(belongsTo(userId))
                .and(inCategory(categoryId))
                .and(onOrAfter(from))
                .and(onOrBefore(to));
        return PageResponse.from(expenseRepository.findAll(spec, pageable), ExpenseResponse::from);
    }

    @Transactional(readOnly = true)
    public ExpenseResponse findById(Long id) {
        return ExpenseResponse.from(getOwnedExpense(id, currentUserProvider.getCurrentUserId()));
    }

    @Transactional
    public ExpenseResponse create(ExpenseRequest request) {
        Long userId = currentUserProvider.getCurrentUserId();
        Expense expense = Expense.builder()
                .user(userRepository.getReferenceById(userId))
                .category(categoryService.getOwnedCategory(request.categoryId(), userId))
                .amount(request.amount())
                .description(request.description())
                .expenseDate(request.expenseDate())
                .build();
        return ExpenseResponse.from(expenseRepository.save(expense));
    }

    @Transactional
    public ExpenseResponse update(Long id, ExpenseRequest request) {
        Long userId = currentUserProvider.getCurrentUserId();
        Expense expense = getOwnedExpense(id, userId);
        expense.setCategory(categoryService.getOwnedCategory(request.categoryId(), userId));
        expense.setAmount(request.amount());
        expense.setDescription(request.description());
        expense.setExpenseDate(request.expenseDate());
        return ExpenseResponse.from(expenseRepository.saveAndFlush(expense));
    }

    @Transactional
    public void delete(Long id) {
        expenseRepository.delete(getOwnedExpense(id, currentUserProvider.getCurrentUserId()));
    }

    private Expense getOwnedExpense(Long id, Long userId) {
        return expenseRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> ResourceNotFoundException.of("Expense", id));
    }
}
