package com.cydmodulares.platform.ai.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "ai_query_logs")
public class AiQueryLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pregunta", nullable = false, length = 1000)
    private String pregunta;

    @Column(name = "respuesta", nullable = false, length = 4000)
    private String respuesta;

    @Column(name = "proveedor", nullable = false, length = 40)
    private String proveedor;

    @Column(name = "con_citas", nullable = false)
    private boolean conCitas;

    @Column(name = "citas", nullable = false)
    private int citas;

    @Column(name = "perfil", nullable = false, length = 20)
    private String perfil;

    @Column(name = "usuario", nullable = false, length = 30)
    private String usuario;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;

    protected AiQueryLog() {
    }

    public AiQueryLog(
            String pregunta,
            String respuesta,
            String proveedor,
            boolean conCitas,
            int citas,
            String perfil,
            String usuario
    ) {
        this.pregunta = recortar(pregunta, 1000);
        this.respuesta = recortar(respuesta, 4000);
        this.proveedor = proveedor;
        this.conCitas = conCitas;
        this.citas = citas;
        this.perfil = perfil;
        this.usuario = usuario;
        this.fechaCreacion = LocalDateTime.now();
    }

    private static String recortar(String valor, int maximo) {
        if (valor == null) {
            return "";
        }
        return valor.length() <= maximo ? valor : valor.substring(0, maximo);
    }

    public Long getId() {
        return id;
    }

    public String getPregunta() {
        return pregunta;
    }

    public String getRespuesta() {
        return respuesta;
    }

    public String getProveedor() {
        return proveedor;
    }

    public boolean isConCitas() {
        return conCitas;
    }

    public int getCitas() {
        return citas;
    }

    public String getPerfil() {
        return perfil;
    }

    public String getUsuario() {
        return usuario;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }
}
