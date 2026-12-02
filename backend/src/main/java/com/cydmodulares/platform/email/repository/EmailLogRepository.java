package com.cydmodulares.platform.email.repository;

import com.cydmodulares.platform.email.model.EmailLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EmailLogRepository extends JpaRepository<EmailLog, Long> {

    List<EmailLog> findTop100ByOrderByFechaCreacionDesc();
}
