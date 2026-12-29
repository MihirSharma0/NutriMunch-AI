package com.nutrition.controller;

import com.nutrition.dto.PageResponse;
import com.nutrition.entity.Role;
import com.nutrition.security.CustomUserDetails;
import com.nutrition.service.WalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Financial Transaction Ledger Controller.
 * Single canonical endpoint for wallet transactions and audit logs, with optional pagination.
 */
@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final WalletService walletService;

    @GetMapping
    public ResponseEntity<?> getTransactions(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam(value = "userId", required = false) Long queryUserId,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size) {

        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        Role role = userDetails.getRole();
        Long myId = userDetails.getId();

        List<Map<String, Object>> list;
        if (role == Role.ADMIN) {
            list = (queryUserId != null)
                    ? walletService.getUserTransactionHistory(queryUserId)
                    : walletService.getAllTransactionsLedger();
        } else {
            list = walletService.getUserTransactionHistory(myId);
        }

        if (page != null || size != null) {
            return ResponseEntity.ok(PageResponse.slice(
                    list, page != null ? page : 0, size != null ? size : 20));
        }
        return ResponseEntity.ok(list);
    }
}
