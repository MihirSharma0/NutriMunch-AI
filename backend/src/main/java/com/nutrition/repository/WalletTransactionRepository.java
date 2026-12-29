package com.nutrition.repository;

import com.nutrition.entity.WalletTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA Repository for WalletTransaction entities.
Manages double-entry audit ledgers, escrow holds, and transaction history.
 */
public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, Long> {
    /**
     * Executes query to find by transaction reference.
     */
    Optional<WalletTransaction> findByTransactionReference(String transactionReference);
    /**
     * Executes query to find all by order by created at desc.
     */
    List<WalletTransaction> findAllByOrderByCreatedAtDesc();
    /**
     * Executes query to find by initiator id or recipient id order by created at desc.
     */
    List<WalletTransaction> findByInitiatorIdOrRecipientIdOrderByCreatedAtDesc(Long initiatorId, Long recipientId);

    /**
     * Fetches all transactions touching a user or either side of their wallet without scanning the full table.
     */
    @Query("SELECT t FROM WalletTransaction t " +
           "WHERE (t.initiator IS NOT NULL AND t.initiator.id = :userId) " +
           "OR (t.recipient IS NOT NULL AND t.recipient.id = :userId) " +
           "OR (t.sourceWallet IS NOT NULL AND t.sourceWallet.id = :walletId) " +
           "OR (t.targetWallet IS NOT NULL AND t.targetWallet.id = :walletId) " +
           "ORDER BY t.createdAt DESC")
    List<WalletTransaction> findByUserOrWalletOrderByCreatedAtDesc(
            @Param("userId") Long userId,
            @Param("walletId") Long walletId);

    List<WalletTransaction> findByAppointmentIdAndTransactionTypeIgnoreCase(Long appointmentId, String transactionType);

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM WalletTransaction t " +
           "WHERE UPPER(t.transactionType) IN ('ESCROW_RELEASE', 'SERVICE_PAYMENT') " +
           "AND UPPER(t.status) = 'SUCCESS'")
    BigDecimal sumCompletedConsultationRevenue();
    /**
     * Executes query to delete by initiator id or recipient id.
     */
    void deleteByInitiatorIdOrRecipientId(Long initiatorId, Long recipientId);
    /**
     * Executes query to delete by source wallet user id or target wallet user id.
     */
    void deleteBySourceWallet_User_IdOrTargetWallet_User_Id(Long sourceUserId, Long targetUserId);
}
