package com.geronex.backend.catalogo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Tabla imagen_servicio: la foto que el responsable de proveedores sube para un servicio.
 * Se guarda en la base (no en una carpeta) para que funcione igual en cualquier servidor.
 */
@Entity
@Table(name = "imagen_servicio")
public class ImagenServicio {

    @Id
    @Column(name = "id_servicio")
    private Integer idServicio;

    /** image/jpeg, image/png, image/webp o image/gif */
    @Column(name = "tipo", nullable = false, length = 30)
    private String tipo;

    @Column(name = "datos", nullable = false, columnDefinition = "MEDIUMBLOB")
    private byte[] datos;

    @Column(name = "fecha_actualizacion", nullable = false)
    private LocalDateTime fechaActualizacion;

    public Integer getIdServicio() { return idServicio; }
    public String getTipo() { return tipo; }
    public byte[] getDatos() { return datos; }
    public LocalDateTime getFechaActualizacion() { return fechaActualizacion; }

    public void setIdServicio(Integer idServicio) { this.idServicio = idServicio; }
    public void setTipo(String tipo) { this.tipo = tipo; }
    public void setDatos(byte[] datos) { this.datos = datos; }
    public void setFechaActualizacion(LocalDateTime fechaActualizacion) { this.fechaActualizacion = fechaActualizacion; }
}
