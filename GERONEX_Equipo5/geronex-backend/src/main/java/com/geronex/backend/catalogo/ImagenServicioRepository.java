package com.geronex.backend.catalogo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ImagenServicioRepository extends JpaRepository<ImagenServicio, Integer> {

    /** Solo id y fecha (sin cargar la imagen): para saber que servicios tienen foto. */
    @Query("select i.idServicio, i.fechaActualizacion from ImagenServicio i")
    List<Object[]> versiones();
}
