package com.cydmodulares.platform.auth.reset.repository;

import com.cydmodulares.platform.auth.reset.model.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    long countByUsuarioIdAndCreadoEnAfter(Long usuarioId, LocalDateTime desde);

    @Modifying
    @Query("update PasswordResetToken t set t.usadoEn = :ahora "
            + "where t.usuarioId = :usuarioId and t.usadoEn is null")
    void marcarUsados(@Param("usuarioId") Long usuarioId, @Param("ahora") LocalDateTime ahora);
}
