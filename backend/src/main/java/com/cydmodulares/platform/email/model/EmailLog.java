package com.cydmodulares.platform.email.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "email_logs")
public class EmailLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "destinatario", nullable = false, length = 150)
    private String destinatario;

    @Column(name = "nombre_destinatario", nullable = false, length = 150)
    private String nombreDestinatario;

    @Column(name = "asunto", nullable = false, length = 200)
    private String asunto;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoEmail estado;

    @Column(name = "proveedor_id", length = 100)
    private String proveedorId;

    @Column(name = "error", length = 500)
    private String error;

    @Column(name = "creado_por", nullable = false, length = 30)
    private String creadoPor;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;

    protected EmailLog() {
    }

    private EmailLog(
            String destinatario,
            String nombreDestinatario,
            String asunto,
            EstadoEmail estado,
            String proveedorId,
            String error,
            String creadoPor
    ) {
        this.destinatario = destinatario;
        this.nombreDestinatario = nombreDestinatario;
        this.asunto = asunto;
        this.estado = estado;
        this.proveedorId = proveedorId;
        this.error = error;
        this.creadoPor = creadoPor;
        this.fechaCreacion = LocalDateTime.now();
    }

    public static EmailLog enviado(String destinatario, String nombre, String asunto, String proveedorId, String creadoPor) {
        return new EmailLog(destinatario, nombre, asunto, EstadoEmail.ENVIADO, proveedorId, null, creadoPor);
    }

    public static EmailLog fallido(String destinatario, String nombre, String asunto, String error, String creadoPor) {
        return new EmailLog(destinatario, nombre, asunto, EstadoEmail.FALLIDO, null, error, creadoPor);
    }

    public Long getId() {
        return id;
    }

    public String getDestinatario() {
        return destinatario;
    }

    public String getNombreDestinatario() {
        return nombreDestinatario;
    }

    public String getAsunto() {
        return asunto;
    }

    public EstadoEmail getEstado() {
        return estado;
    }

    public String getProveedorId() {
        return proveedorId;
    }

    public String getError() {
        return error;
    }

    public String getCreadoPor() {
        return creadoPor;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }
}
