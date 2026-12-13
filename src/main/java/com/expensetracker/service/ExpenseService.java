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
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;

import static com.expensetracker.repository.ExpenseSpecifications.*;

@Service
@RequiredArgsConstructor
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;
    private final CategoryService categoryService;
    private final CurrentUserProvider currentUserProvider;
    private final ObjectProvider<ReceiptStorageService> receiptStorageProvider;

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
        Expense expense = getOwnedExpense(id, currentUserProvider.getCurrentUserId());
        if (expense.getReceiptKey() != null) {
            ReceiptStorageService storage = receiptStorageProvider.getIfAvailable();
            if (storage != null) {
                storage.delete(expense.getReceiptKey());
            }
        }
        expenseRepository.delete(expense);
    }

    @Transactional
    public ExpenseResponse uploadReceipt(Long id, MultipartFile file) {
        Long userId = currentUserProvider.getCurrentUserId();
        Expense expense = getOwnedExpense(id, userId);
        ReceiptStorageService storage = requireReceiptStorage();

        if (expense.getReceiptKey() != null) {
            storage.delete(expense.getReceiptKey());
        }
        ReceiptStorageService.StoredReceipt stored = storage.upload(userId, id, file);
        expense.setReceiptKey(stored.key());
        expense.setReceiptFilename(stored.filename());
        expense.setReceiptContentType(stored.contentType());
        return ExpenseResponse.from(expenseRepository.saveAndFlush(expense));
    }

    @Transactional(readOnly = true)
    public ReceiptStorageService.ReceiptDownload downloadReceipt(Long id) {
        Expense expense = getOwnedExpense(id, currentUserProvider.getCurrentUserId());
        if (expense.getReceiptKey() == null) {
            throw ResourceNotFoundException.of("Receipt for expense", id);
        }
        return requireReceiptStorage().download(
                expense.getReceiptKey(),
                expense.getReceiptFilename(),
                expense.getReceiptContentType());
    }

    @Transactional
    public void deleteReceipt(Long id) {
        Expense expense = getOwnedExpense(id, currentUserProvider.getCurrentUserId());
        if (expense.getReceiptKey() == null) {
            throw ResourceNotFoundException.of("Receipt for expense", id);
        }
        requireReceiptStorage().delete(expense.getReceiptKey());
        expense.setReceiptKey(null);
        expense.setReceiptFilename(null);
        expense.setReceiptContentType(null);
        expenseRepository.saveAndFlush(expense);
    }

    private ReceiptStorageService requireReceiptStorage() {
        ReceiptStorageService storage = receiptStorageProvider.getIfAvailable();
        if (storage == null) {
            throw new BadRequestException("S3 receipt storage is disabled (configure AWS_S3_ENABLED=true)");
        }
        return storage;
    }

    private Expense getOwnedExpense(Long id, Long userId) {
        return expenseRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> ResourceNotFoundException.of("Expense", id));
    }
}
