package com.playtestmanager.repository;

import com.playtestmanager.model.TokenTransaction;
import com.playtestmanager.model.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TokenTransactionRepository extends JpaRepository<TokenTransaction, Long> {

    /** Everything a user sent or received, newest first. */
    @Query("select t from TokenTransaction t where t.fromUser.id = :userId or t.toUser.id = :userId "
            + "order by t.createdAt desc, t.id desc")
    List<TokenTransaction> findHistory(@Param("userId") Long userId);

    @Query("select coalesce(sum(t.tokens), 0) from TokenTransaction t where t.toUser.id = :userId")
    long sumReceived(@Param("userId") Long userId);

    @Query("select coalesce(sum(t.tokens), 0) from TokenTransaction t where t.fromUser.id = :userId")
    long sumSent(@Param("userId") Long userId);

    @Query("select coalesce(sum(t.tokens), 0) from TokenTransaction t "
            + "where t.playtest.id = :playtestId and t.type = :type")
    long sumForPlaytest(@Param("playtestId") Long playtestId, @Param("type") TransactionType type);
}
