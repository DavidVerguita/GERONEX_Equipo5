package com.geronex.backend.proveedores;

import com.geronex.backend.catalogo.CatalogoService;
import com.geronex.backend.catalogo.CategoriaServicio;
import com.geronex.backend.catalogo.CategoriaServicioRepository;
import com.geronex.backend.catalogo.Disponibilidad;
import com.geronex.backend.catalogo.DisponibilidadRepository;
import com.geronex.backend.catalogo.ImagenServicio;
import com.geronex.backend.catalogo.ImagenServicioRepository;
import com.geronex.backend.catalogo.Proveedor;
import com.geronex.backend.catalogo.ProveedorRepository;
import com.geronex.backend.catalogo.Servicio;
import com.geronex.backend.catalogo.ServicioRepository;
import com.geronex.backend.dto.ProveedoresDto.ProveedorRequest;
import com.geronex.backend.dto.ProveedoresDto.ProveedorResponse;
import com.geronex.backend.dto.ProveedoresDto.ServicioGestionResponse;
import com.geronex.backend.dto.ProveedoresDto.ServicioRequest;
import com.geronex.backend.error.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Altas, cambios y bajas logicas de proveedores y servicios; cupos e imagenes. */
@Service
public class ProveedoresService {

    /** 2 MB: la web y la app reducen la foto antes de subirla, asi que sobra. */
    static final int MAXIMO_IMAGEN = 2 * 1024 * 1024;

    private final ProveedorRepository proveedorRepository;
    private final ServicioRepository servicioRepository;
    private final CategoriaServicioRepository categoriaRepository;
    private final DisponibilidadRepository disponibilidadRepository;
    private final ImagenServicioRepository imagenRepository;
    private final CatalogoService catalogoService;

    public ProveedoresService(ProveedorRepository proveedorRepository, ServicioRepository servicioRepository,
                              CategoriaServicioRepository categoriaRepository,
                              DisponibilidadRepository disponibilidadRepository,
                              ImagenServicioRepository imagenRepository, CatalogoService catalogoService) {
        this.proveedorRepository = proveedorRepository;
        this.servicioRepository = servicioRepository;
        this.categoriaRepository = categoriaRepository;
        this.disponibilidadRepository = disponibilidadRepository;
        this.imagenRepository = imagenRepository;
        this.catalogoService = catalogoService;
    }

    // ------------------------------------------------------------ proveedores

    @Transactional(readOnly = true)
    public List<ProveedorResponse> proveedores() {
        Map<Integer, Long> conteo = servicioRepository.findAll().stream()
                .collect(Collectors.groupingBy(s -> s.getProveedor().getIdProveedor(), Collectors.counting()));
        return proveedorRepository.findAllByOrderByNombreAsc().stream()
                .map(p -> respuesta(p, conteo.getOrDefault(p.getIdProveedor(), 0L)))
                .toList();
    }

    /** id null = alta; si no, cambio. */
    @Transactional
    public ProveedorResponse guardarProveedor(Integer id, ProveedorRequest datos) {
        String nombre = datos.nombre().trim();
        boolean repetido = id == null ? proveedorRepository.existsByNombreIgnoreCase(nombre)
                : proveedorRepository.existsByNombreIgnoreCaseAndIdProveedorNot(nombre, id);
        if (repetido) {
            throw new ApiException(HttpStatus.CONFLICT, "Ya existe un proveedor con ese nombre");
        }
        Proveedor p = id == null ? new Proveedor() : buscarProveedor(id);
        p.setNombre(nombre);
        p.setTelefono(vacioANull(datos.telefono()));
        String correo = vacioANull(datos.correo());
        p.setCorreo(correo == null ? null : correo.toLowerCase(Locale.ROOT));
        if (id == null) {
            p.setEstatus(Proveedor.ESTATUS_ACTIVO);
        }
        proveedorRepository.save(p);
        return respuesta(p, id == null ? 0 : servicioRepository.countByProveedorIdProveedor(id));
    }

    @Transactional
    public ProveedorResponse estatusProveedor(Integer id, String estatus) {
        Proveedor p = buscarProveedor(id);
        p.setEstatus(estatus);
        return respuesta(p, servicioRepository.countByProveedorIdProveedor(id));
    }

    // ------------------------------------------------------------ servicios

    @Transactional(readOnly = true)
    public List<ServicioGestionResponse> servicios() {
        Map<Integer, Disponibilidad> cupos = disponibilidadRepository.findAll().stream()
                .collect(Collectors.toMap(d -> d.getServicio().getIdServicio(), Function.identity()));
        Map<Integer, String> imagenes = catalogoService.rutasDeImagen();
        return servicioRepository.findTodosConDetalle().stream()
                .map(s -> respuesta(s, cupos.get(s.getIdServicio()), imagenes.get(s.getIdServicio())))
                .toList();
    }

    @Transactional
    public ServicioGestionResponse guardarServicio(Integer id, ServicioRequest datos) {
        CategoriaServicio categoria = categoriaRepository.findById(datos.idCategoria())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "El tipo de servicio no existe"));
        Proveedor proveedor = buscarProveedor(datos.idProveedor());
        if (!Proveedor.ESTATUS_ACTIVO.equals(proveedor.getEstatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "El proveedor está inactivo: actívalo o elige otro");
        }

        Servicio s = id == null ? new Servicio() : buscarServicio(id);
        s.setCategoria(categoria);
        s.setProveedor(proveedor);
        s.setNombre(datos.nombre().trim());
        s.setDescripcion(vacioANull(datos.descripcion()));
        s.setDestino(datos.destino().trim());
        s.setPrecio(datos.precio());
        s.setUnidad(datos.unidad());
        if (id == null) {
            s.setEstatus(Servicio.ESTATUS_ACTIVO);
        }
        servicioRepository.save(s);

        // Mismo candado que al confirmar reservaciones, para no pisar un descuento de cupo al mismo tiempo
        Disponibilidad d = id == null ? null : disponibilidadRepository.bloquearPorServicio(id).orElse(null);
        if (d == null) {
            d = new Disponibilidad();
            d.setServicio(s);
        }
        if (!d.cambiarTotal(datos.cupoTotal())) {
            throw new ApiException(HttpStatus.CONFLICT, "El cupo total no puede ser menor que los lugares ya reservados ("
                    + (d.getCupoTotal() - d.getCupoDisponible()) + ")");
        }
        disponibilidadRepository.save(d);
        return respuesta(s, d, catalogoService.rutasDeImagen().get(s.getIdServicio()));
    }

    /** Baja logica: INACTIVO lo quita del catalogo; las cotizaciones y reservaciones viejas no cambian. */
    @Transactional
    public ServicioGestionResponse estatusServicio(Integer id, String estatus) {
        Servicio s = buscarServicio(id);
        s.setEstatus(estatus);
        return respuesta(s, disponibilidadRepository.findByServicioIdServicio(id).orElse(null),
                catalogoService.rutasDeImagen().get(id));
    }

    @Transactional
    public ServicioGestionResponse guardarImagen(Integer id, byte[] datos) {
        Servicio s = buscarServicio(id);
        if (datos == null || datos.length == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No llegó ninguna imagen");
        }
        if (datos.length > MAXIMO_IMAGEN) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La imagen pesa más de 2 MB");
        }
        String tipo = tipoDeImagen(datos);
        if (tipo == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "El archivo no es una imagen JPG, PNG, WEBP o GIF");
        }
        ImagenServicio imagen = imagenRepository.findById(id).orElseGet(ImagenServicio::new);
        imagen.setIdServicio(id);
        imagen.setTipo(tipo);
        imagen.setDatos(datos);
        imagen.setFechaActualizacion(LocalDateTime.now());
        imagenRepository.save(imagen);
        return respuesta(s, disponibilidadRepository.findByServicioIdServicio(id).orElse(null),
                catalogoService.rutasDeImagen().get(id));
    }

    /**
     * El tipo se decide por los primeros bytes del archivo, no por lo que diga el navegador:
     * asi nadie puede subir un HTML o un script disfrazado de imagen.
     */
    static String tipoDeImagen(byte[] b) {
        if (b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "image/png";
        }
        if (b.length > 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        if (b.length > 6 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8') {
            return "image/gif";
        }
        return null;
    }

    // ------------------------------------------------------------ apoyo

    private Proveedor buscarProveedor(Integer id) {
        return proveedorRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "El proveedor no existe"));
    }

    private Servicio buscarServicio(Integer id) {
        return servicioRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "El servicio no existe"));
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static ProveedorResponse respuesta(Proveedor p, long servicios) {
        return new ProveedorResponse(p.getIdProveedor(), p.getNombre(), p.getTelefono(), p.getCorreo(),
                p.getEstatus(), servicios);
    }

    private static ServicioGestionResponse respuesta(Servicio s, Disponibilidad d, String imagen) {
        return new ServicioGestionResponse(s.getIdServicio(), s.getNombre(), s.getDescripcion(), s.getDestino(),
                s.getCategoria().getIdCategoria(), s.getCategoria().getNombre(),
                s.getProveedor().getIdProveedor(), s.getProveedor().getNombre(),
                s.getPrecio(), s.getUnidad(),
                d == null ? 0 : d.getCupoTotal(), d == null ? 0 : d.getCupoDisponible(),
                s.getEstatus(), imagen);
    }
}
