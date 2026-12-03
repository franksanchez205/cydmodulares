package com.cydmodulares.platform.ai.repository;

import com.cydmodulares.platform.ai.model.AiQueryLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AiQueryLogRepository extends JpaRepository<AiQueryLog, Long> {

    List<AiQueryLog> findTop50ByOrderByFechaCreacionDesc();
}
