package com.example.geronex;

import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Alta o cambio de un servicio del catalogo (POST/PUT /gestion/servicios) con su foto
 * (PUT /gestion/servicios/{id}/imagen). La foto se elige de la galeria y se reduce antes de subirla.
 */
public class ServicioFormActivity extends BaseActivity {

    public static final String EXTRA_SERVICIO = "servicio";
    private static final String[] UNIDADES = {"por noche", "por persona", "por viaje"};

    private JSONObject servicio; // null = alta
    private final List<JSONObject> categorias = new ArrayList<>();
    private final List<JSONObject> proveedores = new ArrayList<>();
    private byte[] fotoNueva;
    private ImageView ivFoto;
    private Spinner spCategoria, spProveedor, spUnidad;
    private EditText etNombre, etDescripcion, etPrecio, etCupo;
    private AutoCompleteTextView etDestino;
    private TextView tvMensaje, tvNotaFoto, btnGuardar;

    private final ActivityResultLauncher<String> elegirFoto = registerForActivityResult(
            new ActivityResultContracts.GetContent(), this::fotoElegida);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!exigirRol("RESPONSABLE_PROVEEDORES", "ADMINISTRADOR")) return;
        setContentView(R.layout.activity_lista);
        try {
            String json = getIntent().getStringExtra(EXTRA_SERVICIO);
            servicio = json == null ? null : new JSONObject(json);
        } catch (Exception e) {
            servicio = null;
        }
        configurarEncabezado(servicio == null ? "Nuevo servicio" : "Editar servicio");
        findViewById(R.id.etBuscar).setVisibility(View.GONE);
        ((View) findViewById(R.id.etBuscar).getParent()).setVisibility(View.GONE);
        tvMensaje = findViewById(R.id.tvMensaje);
        btnGuardar = findViewById(R.id.btnAccion);
        btnGuardar.setText("Guardar servicio");
        btnGuardar.setVisibility(View.VISIBLE);
        btnGuardar.setOnClickListener(v -> guardar());
        construirFormulario(findViewById(R.id.contLista));
        descargarListas();
    }

    // ------------------------------------------------------------------ formulario

    private void construirFormulario(LinearLayout cont) {
        LinearLayout t = tarjeta(cont);
        ivFoto = new ImageView(this);
        ivFoto.setScaleType(ImageView.ScaleType.CENTER_CROP);
        ivFoto.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(170)));
        if (servicio != null) fotoServicio(ivFoto, servicio); else imagenDestino(ivFoto, "");
        t.addView(ivFoto);
        tvNotaFoto = texto(t, servicio != null && !Formato.texto(servicio, "imagen").isEmpty()
                ? "Tiene foto propia. Elige otra para reemplazarla." : "Sin foto propia: se usa la ilustración del destino.", 2);
        LinearLayout fila = filaBotones(t);
        boton(fila, "Elegir foto de la galería", R.drawable.bg_boton_azul, v -> elegirFoto.launch("image/*"));

        LinearLayout d = tarjeta(cont);
        etiqueta(d, "Tipo de servicio");
        spCategoria = new Spinner(this);
        d.addView(spCategoria);
        etiqueta(d, "Proveedor");
        spProveedor = new Spinner(this);
        d.addView(spProveedor);
        etNombre = campo(d, "Nombre del servicio", "Ej. Hotel Mirador del Mar", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        etiqueta(d, "Destino");
        etDestino = new AutoCompleteTextView(this);
        etDestino.setHint("Ej. Cancún, París, Tokio");
        etDestino.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        etDestino.setThreshold(1);
        d.addView(etDestino);
        alEscribir(etDestino, () -> {
            if (fotoNueva == null && (servicio == null || Formato.texto(servicio, "imagen").isEmpty())) {
                imagenDestino(ivFoto, etDestino.getText().toString());
            }
        });
        etDescripcion = campo(d, "Descripción", "Qué incluye: habitación, comidas, equipaje, guía…",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        etPrecio = campo(d, "Precio (MXN)", "Ej. 2450", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etiqueta(d, "Se cobra");
        spUnidad = new Spinner(this);
        spUnidad.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, UNIDADES));
        d.addView(spUnidad);
        etCupo = campo(d, "Cupo total (lugares, habitaciones…)", "Ej. 20", InputType.TYPE_CLASS_NUMBER);

        if (servicio != null) {
            etNombre.setText(servicio.optString("nombre"));
            etDestino.setText(servicio.optString("destino"));
            etDescripcion.setText(Formato.texto(servicio, "descripcion"));
            etPrecio.setText(servicio.optString("precio"));
            etCupo.setText(String.valueOf(servicio.optInt("cupoTotal")));
            for (int i = 0; i < UNIDADES.length; i++) if (UNIDADES[i].equals(servicio.optString("unidad"))) spUnidad.setSelection(i);
            int reservados = servicio.optInt("cupoTotal") - servicio.optInt("cupoDisponible");
            texto(d, "Reservados: " + reservados + ". Si cambias el cupo total, los lugares libres se ajustan sin perder lo reservado.", 2);

            boolean activo = "ACTIVO".equals(servicio.optString("estatus"));
            LinearLayout e = tarjeta(cont);
            tituloConEstatus(e, "Estatus en el catálogo", servicio.optString("estatus"));
            texto(e, activo ? "Si lo desactivas ya no aparecerá en el catálogo ni se podrá cotizar." : "Está oculto del catálogo.", 2);
            boton(filaBotones(e), activo ? "Desactivar servicio" : "Activar servicio", activo ? R.drawable.bg_boton_rojo : R.drawable.bg_boton_verde,
                    v -> cambiarEstatus(activo ? "INACTIVO" : "ACTIVO"));
        } else {
            etCupo.setText("10");
        }
    }

    private void etiqueta(LinearLayout padre, String texto) {
        TextView tv = texto(padre, texto, 2);
        tv.setPadding(0, dp(10), 0, 0);
    }

    private EditText campo(LinearLayout padre, String etiqueta, String pista, int tipo) {
        etiqueta(padre, etiqueta);
        EditText et = new EditText(this);
        et.setHint(pista);
        et.setInputType(tipo);
        padre.addView(et);
        return et;
    }

    private void descargarListas() {
        cargando(true);
        ApiClient.llamarLista(this, "GET", "/categorias", null, new ApiClient.RespuestaLista() {
            @Override
            public void onExito(JSONArray lista) {
                categorias.clear();
                List<String> nombres = new ArrayList<>();
                int sel = 0;
                for (int i = 0; i < lista.length(); i++) {
                    JSONObject c = lista.optJSONObject(i);
                    categorias.add(c);
                    nombres.add(Formato.nombreCategoria(c.optString("nombre")));
                    if (servicio != null && c.optInt("idCategoria") == servicio.optInt("idCategoria")) sel = i;
                }
                spCategoria.setAdapter(new ArrayAdapter<>(ServicioFormActivity.this, android.R.layout.simple_spinner_dropdown_item, nombres));
                spCategoria.setSelection(sel);
                spCategoria.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                        if (servicio != null) return; // al editar se respeta la unidad guardada
                        String n = categorias.get(pos).optString("nombre"); // misma sugerencia que la web
                        spUnidad.setSelection("HOTEL".equals(n) ? 0 : "TRANSPORTE".equals(n) ? 2 : 1);
                    }

                    @Override
                    public void onNothingSelected(android.widget.AdapterView<?> p) {
                    }
                });
            }

            @Override
            public void onError(int estado, String mensaje) {
                manejarError(estado, mensaje, tvMensaje);
            }
        });
        ApiClient.llamarLista(this, "GET", "/gestion/proveedores", null, new ApiClient.RespuestaLista() {
            @Override
            public void onExito(JSONArray lista) {
                cargando(false);
                proveedores.clear();
                List<String> nombres = new ArrayList<>();
                int sel = 0;
                for (int i = 0; i < lista.length(); i++) {
                    JSONObject p = lista.optJSONObject(i);
                    boolean actual = servicio != null && p.optInt("idProveedor") == servicio.optInt("idProveedor");
                    if (!"ACTIVO".equals(p.optString("estatus")) && !actual) continue; // solo activos (y el actual)
                    if (actual) sel = proveedores.size();
                    proveedores.add(p);
                    nombres.add(p.optString("nombre") + ("ACTIVO".equals(p.optString("estatus")) ? "" : " (inactivo)"));
                }
                spProveedor.setAdapter(new ArrayAdapter<>(ServicioFormActivity.this, android.R.layout.simple_spinner_dropdown_item, nombres));
                spProveedor.setSelection(sel);
            }

            @Override
            public void onError(int estado, String mensaje) {
                cargando(false);
                manejarError(estado, mensaje, tvMensaje);
            }
        });
        // Destinos existentes para autocompletar (asi no se escribe "Cancun" y "Cancún" como dos destinos)
        ApiClient.llamarLista(this, "GET", "/servicios", null, new ApiClient.RespuestaLista() {
            @Override
            public void onExito(JSONArray lista) {
                Set<String> destinos = new LinkedHashSet<>();
                for (int i = 0; i < lista.length(); i++) destinos.add(lista.optJSONObject(i).optString("destino"));
                etDestino.setAdapter(new ArrayAdapter<>(ServicioFormActivity.this, android.R.layout.simple_dropdown_item_1line, new ArrayList<>(destinos)));
            }

            @Override
            public void onError(int estado, String mensaje) {
                // sin sugerencias: se puede escribir el destino a mano
            }
        });
    }

    private void fotoElegida(Uri uri) {
        if (uri == null) return;
        fotoNueva = Imagenes.prepararParaSubir(this, uri);
        if (fotoNueva == null) {
            mostrarMensaje(tvMensaje, "No se pudo leer esa imagen. Elige una foto JPG o PNG.", false);
            return;
        }
        ivFoto.setImageBitmap(android.graphics.BitmapFactory.decodeByteArray(fotoNueva, 0, fotoNueva.length));
        tvNotaFoto.setText("Foto lista (" + (fotoNueva.length / 1024) + " KB). Se sube al guardar.");
    }

    // ------------------------------------------------------------------ guardar

    private void guardar() {
        if (categorias.isEmpty() || proveedores.isEmpty()) {
            mostrarMensaje(tvMensaje, "Todavía se están cargando los tipos y proveedores. Intenta en un momento.", false);
            return;
        }
        JSONObject cuerpo;
        try {
            cuerpo = new JSONObject()
                    .put("idCategoria", categorias.get(spCategoria.getSelectedItemPosition()).optInt("idCategoria"))
                    .put("idProveedor", proveedores.get(spProveedor.getSelectedItemPosition()).optInt("idProveedor"))
                    .put("nombre", etNombre.getText().toString().trim())
                    .put("destino", etDestino.getText().toString().trim())
                    .put("descripcion", etDescripcion.getText().toString().trim())
                    .put("unidad", UNIDADES[spUnidad.getSelectedItemPosition()]);
            // Numeros vacios o mal escritos se mandan como null: el backend responde con el mensaje del campo
            String precio = etPrecio.getText().toString().trim(), cupo = etCupo.getText().toString().trim();
            cuerpo.put("precio", precio.matches("\\d+(\\.\\d{1,2})?") ? Double.parseDouble(precio) : JSONObject.NULL);
            cuerpo.put("cupoTotal", cupo.matches("\\d{1,6}") ? Integer.parseInt(cupo) : JSONObject.NULL);
        } catch (Exception e) {
            mostrarMensaje(tvMensaje, "Revisa los datos del formulario.", false);
            return;
        }
        ocupado(btnGuardar, true);
        cargando(true);
        String ruta = servicio == null ? "/gestion/servicios" : "/gestion/servicios/" + servicio.optInt("idServicio");
        ApiClient.llamar(this, servicio == null ? "POST" : "PUT", ruta, cuerpo, new ApiClient.Respuesta() {
            @Override
            public void onExito(JSONObject guardado) {
                if (fotoNueva == null) {
                    terminar("Servicio guardado: " + guardado.optString("nombre") + ".");
                    return;
                }
                ApiClient.subirImagen(ServicioFormActivity.this, "/gestion/servicios/" + guardado.optInt("idServicio") + "/imagen",
                        fotoNueva, new ApiClient.Respuesta() {
                            @Override
                            public void onExito(JSONObject datos) {
                                terminar("Servicio y foto guardados.");
                            }

                            @Override
                            public void onError(int estado, String mensaje) {
                                // El servicio ya quedo guardado; se cambia a modo edicion para reintentar la foto
                                servicio = guardado;
                                fallo(estado, "El servicio se guardó, pero la foto no: " + mensaje);
                            }
                        });
            }

            @Override
            public void onError(int estado, String mensaje) {
                fallo(estado, mensaje);
            }
        });
    }

    private void cambiarEstatus(String estatus) {
        Runnable cambiar = () -> {
            cargando(true);
            try {
                ApiClient.llamar(this, "PATCH", "/gestion/servicios/" + servicio.optInt("idServicio") + "/estatus",
                        new JSONObject().put("estatus", estatus), new ApiClient.Respuesta() {
                            @Override
                            public void onExito(JSONObject datos) {
                                terminar("INACTIVO".equals(estatus) ? "Servicio desactivado." : "Servicio activado.");
                            }

                            @Override
                            public void onError(int estado, String mensaje) {
                                fallo(estado, mensaje);
                            }
                        });
            } catch (Exception ignorada) {
                // JSONObject.put con texto no falla
            }
        };
        if ("INACTIVO".equals(estatus)) {
            confirmar("¿Desactivar este servicio?", "Ya no aparecerá en el catálogo ni se podrá cotizar. Las cotizaciones y reservaciones que ya lo tienen no cambian.", "Desactivar", cambiar);
        } else {
            cambiar.run();
        }
    }

    private void terminar(String mensaje) {
        cargando(false);
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show();
        finish();
    }

    private void fallo(int estado, String mensaje) {
        cargando(false);
        ocupado(btnGuardar, false);
        manejarError(estado, mensaje, tvMensaje);
        ((android.widget.ScrollView) tvMensaje.getParent().getParent()).smoothScrollTo(0, 0);
    }
}
