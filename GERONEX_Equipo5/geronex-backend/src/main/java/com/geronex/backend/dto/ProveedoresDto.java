package com.geronex.backend.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Solicitudes y respuestas del modulo del responsable de proveedores. */
public final class ProveedoresDto {

    private ProveedoresDto() {
    }

    public record ProveedorRequest(

            @NotBlank(message = "El nombre del proveedor es obligatorio")
            @Size(max = 100, message = "El nombre no puede tener más de 100 caracteres")
            String nombre,

            @Pattern(regexp = "^$|^[0-9]{10}$", message = "El teléfono debe tener exactamente 10 dígitos")
            String telefono,

            @Email(message = "El correo no tiene un formato válido")
            @Size(max = 254, message = "El correo es demasiado largo")
            String correo) {
    }

    public record ProveedorResponse(Integer idProveedor, String nombre, String telefono, String correo,
                                    String estatus, long servicios) {
    }

    public record ServicioRequest(

            @NotNull(message = "Elige el tipo de servicio")
            Integer idCategoria,

            @NotNull(message = "Elige el proveedor")
            Integer idProveedor,

            @NotBlank(message = "El nombre del servicio es obligatorio")
            @Size(max = 100, message = "El nombre no puede tener más de 100 caracteres")
            String nombre,

            @Size(max = 500, message = "La descripción no puede tener más de 500 caracteres")
            String descripcion,

            @NotBlank(message = "El destino es obligatorio")
            @Size(max = 100, message = "El destino no puede tener más de 100 caracteres")
            String destino,

            @NotNull(message = "El precio es obligatorio")
            @DecimalMin(value = "0.00", message = "El precio no puede ser negativo")
            @DecimalMax(value = "99999999.99", message = "El precio es demasiado alto")
            BigDecimal precio,

            @NotBlank(message = "Elige cómo se cobra")
            @Pattern(regexp = "por noche|por persona|por viaje", message = "La unidad debe ser por noche, por persona o por viaje")
            String unidad,

            @NotNull(message = "El cupo es obligatorio")
            @Min(value = 0, message = "El cupo no puede ser negativo")
            @Max(value = 10000, message = "El cupo no puede pasar de 10000")
            Integer cupoTotal) {
    }

    public record ServicioGestionResponse(
            Integer idServicio,
            String nombre,
            String descripcion,
            String destino,
            Integer idCategoria,
            String categoria,
            Integer idProveedor,
            String proveedor,
            BigDecimal precio,
            String unidad,
            Integer cupoTotal,
            Integer cupoDisponible,
            String estatus,
            String imagen) {
    }

    public record EstatusRequest(

            @NotBlank(message = "El estatus es obligatorio")
            @Pattern(regexp = "ACTIVO|INACTIVO", message = "El estatus debe ser ACTIVO o INACTIVO")
            String estatus) {
    }
}
