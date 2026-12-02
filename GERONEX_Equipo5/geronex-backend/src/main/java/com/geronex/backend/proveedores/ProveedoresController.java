package com.geronex.backend.proveedores;

import com.geronex.backend.dto.ProveedoresDto.EstatusRequest;
import com.geronex.backend.dto.ProveedoresDto.ProveedorRequest;
import com.geronex.backend.dto.ProveedoresDto.ProveedorResponse;
import com.geronex.backend.dto.ProveedoresDto.ServicioGestionResponse;
import com.geronex.backend.dto.ProveedoresDto.ServicioRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Modulo del responsable de proveedores: proveedores, servicios del catalogo, cupos e imagenes.
 * Quien puede usar cada ruta se define en SecurityConfig (RESPONSABLE_PROVEEDORES y ADMINISTRADOR).
 */
@RestController
@RequestMapping("/api/gestion")
public class ProveedoresController {

    private final ProveedoresService servicio;

    public ProveedoresController(ProveedoresService servicio) {
        this.servicio = servicio;
    }

    // ------------------------------------------------------------ proveedores

    @GetMapping("/proveedores")
    public List<ProveedorResponse> proveedores() {
        return servicio.proveedores();
    }

    @PostMapping("/proveedores")
    @ResponseStatus(HttpStatus.CREATED)
    public ProveedorResponse crearProveedor(@Valid @RequestBody ProveedorRequest datos) {
        return servicio.guardarProveedor(null, datos);
    }

    @PutMapping("/proveedores/{id}")
    public ProveedorResponse actualizarProveedor(@PathVariable Integer id, @Valid @RequestBody ProveedorRequest datos) {
        return servicio.guardarProveedor(id, datos);
    }

    @PatchMapping("/proveedores/{id}/estatus")
    public ProveedorResponse estatusProveedor(@PathVariable Integer id, @Valid @RequestBody EstatusRequest datos) {
        return servicio.estatusProveedor(id, datos.estatus());
    }

    // ------------------------------------------------------------ servicios

    /** Todos los servicios, tambien los inactivos (el catalogo publico solo muestra los activos). */
    @GetMapping("/servicios")
    public List<ServicioGestionResponse> servicios() {
        return servicio.servicios();
    }

    @PostMapping("/servicios")
    @ResponseStatus(HttpStatus.CREATED)
    public ServicioGestionResponse crearServicio(@Valid @RequestBody ServicioRequest datos) {
        return servicio.guardarServicio(null, datos);
    }

    @PutMapping("/servicios/{id}")
    public ServicioGestionResponse actualizarServicio(@PathVariable Integer id, @Valid @RequestBody ServicioRequest datos) {
        return servicio.guardarServicio(id, datos);
    }

    @PatchMapping("/servicios/{id}/estatus")
    public ServicioGestionResponse estatusServicio(@PathVariable Integer id, @Valid @RequestBody EstatusRequest datos) {
        return servicio.estatusServicio(id, datos.estatus());
    }

    /** El cuerpo es la imagen tal cual (JPG, PNG, WEBP o GIF), no un JSON. */
    @PutMapping("/servicios/{id}/imagen")
    public ServicioGestionResponse subirImagen(@PathVariable Integer id, @RequestBody byte[] imagen) {
        return servicio.guardarImagen(id, imagen);
    }
}
