package com.bassim.assistantvendeuria.repositories;

import com.bassim.assistantvendeuria.entities.TelegramUpdateLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TelegramUpdateLogRepository extends JpaRepository<TelegramUpdateLog, Long> {

    boolean existsByUpdateId(Long updateId);
}
