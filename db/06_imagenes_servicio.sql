-- =====================================================================
-- GERONEX - Imagenes de los servicios (modulo del responsable de proveedores)
-- REQUISITO: haber ejecutado 03_esquema_negocio.sql.
-- Seguro de volver a ejecutar: usa IF NOT EXISTS. Se ejecuta con root.
--
-- La foto se guarda dentro de la base (MEDIUMBLOB, hasta 16 MB; el backend
-- acepta hasta 2 MB) para que funcione igual en la laptop, en nginx y en Tomcat
-- sin configurar carpetas. Si un servicio no tiene foto, la web y la app usan
-- la ilustracion de su destino.
-- =====================================================================

USE geronex;

CREATE TABLE IF NOT EXISTS imagen_servicio (
    id_servicio          INT          NOT NULL,
    tipo                 VARCHAR(30)  NOT NULL COMMENT 'image/jpeg, image/png, image/webp o image/gif',
    datos                MEDIUMBLOB   NOT NULL,
    fecha_actualizacion  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_imagen_servicio     PRIMARY KEY (id_servicio),
    CONSTRAINT fk_imagen_servicio     FOREIGN KEY (id_servicio) REFERENCES servicio (id_servicio),
    CONSTRAINT ck_imagen_servicio_tipo CHECK (tipo IN ('image/jpeg', 'image/png', 'image/webp', 'image/gif'))
) ENGINE = InnoDB;

SHOW TABLES;
