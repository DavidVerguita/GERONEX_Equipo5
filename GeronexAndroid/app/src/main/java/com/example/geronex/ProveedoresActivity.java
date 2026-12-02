package com.example.geronex;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Modulo del responsable de proveedores (y del administrador), como proveedores.html en la web:
 * servicios del catalogo (activos e inactivos) y proveedores. Tocar un servicio abre su formulario.
 */
public class ProveedoresActivity extends BaseActivity {

    private static final String[] VISTAS = {"SERVICIOS", "PROVEEDORES"};
    private static final String[] CATEGORIAS = {null, "HOTEL", "VUELO", "TRANSPORTE", "PAQUETE"};

    private final List<JSONObject> servicios = new ArrayList<>();
    private final List<JSONObject> proveedores = new ArrayList<>();
    private String vista = "SERVICIOS";
    private String categoria = null;
    private int mostrar = 30;
    private EditText etBuscar;
    private LinearLayout contFiltros, contResumen, contLista;
    private TextView tvMensaje, btnAccion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!exigirRol("RESPONSABLE_PROVEEDORES", "ADMINISTRADOR")) return;
        setContentView(R.layout.activity_lista);
        configurarEncabezado("Proveedores y servicios");
        etBuscar = findViewById(R.id.etBuscar);
        contFiltros = findViewById(R.id.contFiltros);
        contResumen = findViewById(R.id.contResumen);
        contLista = findViewById(R.id.contLista);
        tvMensaje = findViewById(R.id.tvMensaje);
        btnAccion = findViewById(R.id.btnAccion);
        btnAccion.setVisibility(View.VISIBLE);
        btnAccion.setOnClickListener(v -> {
            if ("SERVICIOS".equals(vista)) startActivity(new Intent(this, ServicioFormActivity.class));
            else editarProveedor(null);
        });
        alEscribir(etBuscar, () -> {
            mostrar = 30;
            pintar();
        });
    }

    @Override
    protected void cargar() {
        if (contLista == null) return;
        cargando(true);
        ApiClient.llamarLista(this, "GET", "/gestion/proveedores", null, new ApiClient.RespuestaLista() {
            @Override
            public void onExito(JSONArray lista) {
                proveedores.clear();
                for (int i = 0; i < lista.length(); i++) proveedores.add(lista.optJSONObject(i));
                ApiClient.llamarLista(ProveedoresActivity.this, "GET", "/gestion/servicios", null, new ApiClient.RespuestaLista() {
                    @Override
                    public void onExito(JSONArray lista) {
                        cargando(false);
                        servicios.clear();
                        for (int i = 0; i < lista.length(); i++) servicios.add(lista.optJSONObject(i));
                        pintar();
                    }

                    @Override
                    public void onError(int estado, String mensaje) {
                        cargando(false);
                        manejarError(estado, mensaje, tvMensaje);
                    }
                });
            }

            @Override
            public void onError(int estado, String mensaje) {
                cargando(false);
                manejarError(estado, mensaje, tvMensaje);
            }
        });
    }

    private void pintar() {
        int activos = 0, bajos = 0, provActivos = 0;
        Set<String> destinos = new HashSet<>();
        for (JSONObject s : servicios) {
            if (!"ACTIVO".equals(s.optString("estatus"))) continue;
            activos++;
            destinos.add(s.optString("destino"));
            if (s.optInt("cupoDisponible") <= 5) bajos++;
        }
        for (JSONObject p : proveedores) if ("ACTIVO".equals(p.optString("estatus"))) provActivos++;
        resumen(contResumen, new String[][]{
                {String.valueOf(activos), "Servicios activos"}, {String.valueOf(destinos.size()), "Destinos"},
                {String.valueOf(provActivos), "Proveedores activos"}, {String.valueOf(bajos), "Con cupo bajo o agotado"}});

        // Filtros: vista (servicios / proveedores) y, en servicios, el tipo
        contFiltros.removeAllViews();
        for (String v : VISTAS) {
            TextView c = chip("SERVICIOS".equals(v) ? "Servicios  " + servicios.size() : "Proveedores  " + proveedores.size(), v.equals(vista));
            c.setOnClickListener(x -> {
                vista = v;
                mostrar = 30;
                pintar();
            });
            contFiltros.addView(c);
        }
        if ("SERVICIOS".equals(vista)) {
            for (String cat : CATEGORIAS) {
                TextView c = chip(Formato.nombreCategoria(cat), cat == null ? categoria == null : cat.equals(categoria));
                c.setOnClickListener(x -> {
                    categoria = cat;
                    mostrar = 30;
                    pintar();
                });
                contFiltros.addView(c);
            }
        }
        etBuscar.setHint("SERVICIOS".equals(vista) ? "Buscar por nombre, destino o proveedor" : "Buscar proveedor");
        btnAccion.setText("SERVICIOS".equals(vista) ? "＋  Nuevo servicio" : "＋  Nuevo proveedor");

        contLista.removeAllViews();
        if ("SERVICIOS".equals(vista)) pintarServicios(); else pintarProveedores();
    }

    private void pintarServicios() {
        String texto = Formato.normalizar(etBuscar.getText().toString());
        List<JSONObject> lista = new ArrayList<>();
        for (JSONObject s : servicios) {
            if (categoria != null && !categoria.equals(s.optString("categoria"))) continue;
            if (!texto.isEmpty() && !Formato.normalizar(s.optString("nombre") + " " + s.optString("destino") + " "
                    + s.optString("proveedor")).contains(texto)) continue;
            lista.add(s);
        }
        for (JSONObject s : lista.subList(0, Math.min(mostrar, lista.size()))) {
            LinearLayout t = tarjeta(contLista);
            if (!"ACTIVO".equals(s.optString("estatus"))) t.setAlpha(0.6f);
            LinearLayout fila = new LinearLayout(this);
            fila.setOrientation(LinearLayout.HORIZONTAL);
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            LinearLayout.LayoutParams lpi = new LinearLayout.LayoutParams(dp(92), dp(64));
            lpi.setMarginEnd(dp(12));
            iv.setLayoutParams(lpi);
            fotoServicio(iv, s);
            fila.addView(iv);
            LinearLayout datos = new LinearLayout(this);
            datos.setOrientation(LinearLayout.VERTICAL);
            datos.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            tituloConEstatus(datos, s.optString("nombre"), s.optString("estatus"));
            texto(datos, Formato.nombreCategoria(s.optString("categoria")) + " · " + s.optString("destino") + " · " + s.optString("proveedor"), 2);
            int cupo = s.optInt("cupoDisponible");
            TextView precio = texto(datos, Formato.dinero(s.opt("precio")) + " " + s.optString("unidad") + " · " + cupo + " de "
                    + s.optInt("cupoTotal") + " libres", 0);
            if (cupo <= 5) precio.setTextColor(getColor(cupo == 0 ? R.color.rojo_oscuro : R.color.naranja));
            fila.addView(datos);
            t.addView(fila);
            t.setOnClickListener(v -> {
                Intent i = new Intent(this, ServicioFormActivity.class);
                i.putExtra(ServicioFormActivity.EXTRA_SERVICIO, s.toString());
                startActivity(i);
            });
        }
        if (lista.isEmpty()) vacio(contLista, "No hay servicios con esos filtros.");
        if (lista.size() > mostrar) {
            LinearLayout fila = filaBotones(contLista);
            fila.setGravity(android.view.Gravity.CENTER);
            boton(fila, "Ver más (" + (lista.size() - mostrar) + " restantes)", R.drawable.bg_boton_azul, v -> {
                mostrar += 30;
                pintar();
            });
        }
    }

    private void pintarProveedores() {
        String texto = Formato.normalizar(etBuscar.getText().toString());
        int mostrados = 0;
        for (JSONObject p : proveedores) {
            if (!texto.isEmpty() && !Formato.normalizar(p.optString("nombre") + " " + Formato.texto(p, "correo")).contains(texto)) continue;
            LinearLayout t = tarjeta(contLista);
            tituloConEstatus(t, p.optString("nombre"), p.optString("estatus"));
            String correo = Formato.texto(p, "correo"), tel = Formato.texto(p, "telefono");
            texto(t, (correo.isEmpty() ? "Sin correo" : correo) + " · " + (tel.isEmpty() ? "Sin teléfono" : tel), 2);
            texto(t, p.optLong("servicios") + " servicio(s) en el catálogo", 0);
            LinearLayout fila = filaBotones(t);
            boton(fila, "Ver servicios", R.drawable.bg_boton_claro, v -> {
                vista = "SERVICIOS";
                categoria = null;
                etBuscar.setText(p.optString("nombre"));
            });
            boton(fila, "Editar", R.drawable.bg_boton_claro, v -> editarProveedor(p));
            boolean activo = "ACTIVO".equals(p.optString("estatus"));
            boton(fila, activo ? "Desactivar" : "Activar", activo ? R.drawable.bg_boton_rojo : R.drawable.bg_boton_verde, v -> {
                Runnable cambiar = () -> {
                    try {
                        ApiClient.llamar(this, "PATCH", "/gestion/proveedores/" + p.optInt("idProveedor") + "/estatus",
                                new JSONObject().put("estatus", activo ? "INACTIVO" : "ACTIVO"),
                                respuesta(p.optString("nombre") + " ahora está " + (activo ? "inactivo." : "activo.")));
                    } catch (Exception ignorada) {
                        // JSONObject.put con texto no falla
                    }
                };
                if (activo) confirmar("¿Desactivar este proveedor?", "Ya no se podrá elegir para servicios nuevos. Sus servicios actuales siguen como están.", "Desactivar", cambiar);
                else cambiar.run();
            });
            mostrados++;
        }
        if (mostrados == 0) vacio(contLista, "Ningún proveedor coincide.");
    }

    private void editarProveedor(JSONObject p) {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        EditText nombre = new EditText(this);
        nombre.setHint("Nombre de la empresa");
        nombre.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        EditText tel = new EditText(this);
        tel.setHint("Teléfono (10 dígitos, opcional)");
        tel.setInputType(InputType.TYPE_CLASS_PHONE);
        EditText correo = new EditText(this);
        correo.setHint("Correo (opcional)");
        correo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        if (p != null) {
            nombre.setText(p.optString("nombre"));
            tel.setText(Formato.texto(p, "telefono"));
            correo.setText(Formato.texto(p, "correo"));
        }
        f.addView(nombre);
        f.addView(tel);
        f.addView(correo);
        FrameLayout marco = new FrameLayout(this);
        marco.setPadding(dp(20), dp(8), dp(20), 0);
        marco.addView(f);
        new MaterialAlertDialogBuilder(this)
                .setTitle(p == null ? "Nuevo proveedor" : "Editar proveedor")
                .setView(marco)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar", (d, w) -> {
                    try {
                        JSONObject cuerpo = new JSONObject().put("nombre", nombre.getText().toString().trim())
                                .put("telefono", tel.getText().toString().trim()).put("correo", correo.getText().toString().trim());
                        if (p == null) {
                            ApiClient.llamar(this, "POST", "/gestion/proveedores", cuerpo, respuesta("Proveedor dado de alta. Ya puedes agregarle servicios."));
                        } else {
                            ApiClient.llamar(this, "PUT", "/gestion/proveedores/" + p.optInt("idProveedor"), cuerpo, respuesta("Se guardaron los datos del proveedor."));
                        }
                    } catch (Exception ignorada) {
                        // JSONObject.put con texto no falla
                    }
                })
                .show();
    }

    private ApiClient.Respuesta respuesta(String exito) {
        cargando(true);
        return new ApiClient.Respuesta() {
            @Override
            public void onExito(JSONObject datos) {
                cargando(false);
                mostrarMensaje(tvMensaje, exito, true);
                cargar();
            }

            @Override
            public void onError(int estado, String mensaje) {
                cargando(false);
                manejarError(estado, mensaje, tvMensaje);
            }
        };
    }
}
