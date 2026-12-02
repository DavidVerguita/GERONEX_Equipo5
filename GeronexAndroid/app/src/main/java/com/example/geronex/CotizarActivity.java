package com.example.geronex;

import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * El AGENTE arma la cotizacion de una solicitud NUEVA (POST /cotizaciones), como en agente.html:
 * elige servicios del destino con la cantidad sugerida (noches, personas o 1 viaje) y el total
 * se calcula en el backend con los precios actuales.
 */
public class CotizarActivity extends BaseActivity {

    public static final String EXTRA_ID = "idSolicitud";
    private static final String[] CATEGORIAS = {null, "HOTEL", "VUELO", "TRANSPORTE", "PAQUETE"};

    private int idSolicitud;
    private JSONObject solicitud;
    private final List<JSONObject> servicios = new ArrayList<>();
    private final Map<Integer, Integer> elegidos = new LinkedHashMap<>(); // idServicio -> cantidad
    private String categoria = null;
    private boolean todosLosDestinos = false;
    private EditText etBuscar;
    private LinearLayout contFiltros, contResumen, contLista;
    private TextView tvMensaje, btnEnviar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!exigirRol("AGENTE")) return;
        setContentView(R.layout.activity_lista);
        idSolicitud = getIntent().getIntExtra(EXTRA_ID, -1);
        configurarEncabezado("Cotizar solicitud #" + idSolicitud);
        etBuscar = findViewById(R.id.etBuscar);
        etBuscar.setHint("Buscar servicio, proveedor u otro destino");
        contFiltros = findViewById(R.id.contFiltros);
        contResumen = findViewById(R.id.contResumen);
        contLista = findViewById(R.id.contLista);
        tvMensaje = findViewById(R.id.tvMensaje);
        btnEnviar = findViewById(R.id.btnAccion);
        btnEnviar.setOnClickListener(v -> enviar());
        alEscribir(etBuscar, this::pintarServicios);
        descargar();
    }

    private void descargar() {
        cargando(true);
        ApiClient.llamar(this, "GET", "/solicitudes/" + idSolicitud, null, new ApiClient.Respuesta() {
            @Override
            public void onExito(JSONObject datos) {
                solicitud = datos;
                ApiClient.llamarLista(CotizarActivity.this, "GET", "/servicios", null, new ApiClient.RespuestaLista() {
                    @Override
                    public void onExito(JSONArray lista) {
                        cargando(false);
                        servicios.clear();
                        for (int i = 0; i < lista.length(); i++) servicios.add(lista.optJSONObject(i));
                        pintarSolicitud();
                        pintarServicios();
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

    private void pintarSolicitud() {
        contResumen.removeAllViews();
        LinearLayout t = tarjeta(contResumen);
        tituloConEstatus(t, solicitud.optString("destino"), solicitud.optString("estatus"));
        String inicio = solicitud.optString("fechaInicio"), fin = solicitud.optString("fechaFin");
        texto(t, Formato.fecha(inicio) + " al " + Formato.fecha(fin) + " · " + Formato.noches(inicio, fin) + " noches · "
                + solicitud.optInt("numPersonas") + " persona(s)", 0);
        String presupuesto = Formato.texto(solicitud, "presupuesto");
        texto(t, "Presupuesto del cliente: " + (presupuesto.isEmpty() ? "sin definir" : Formato.dinero(presupuesto)), 0);
        String necesidades = Formato.texto(solicitud, "necesidades");
        if (!necesidades.isEmpty()) texto(t, "“" + necesidades + "”", 2);

        EditText notas = new EditText(this);
        notas.setId(View.generateViewId());
        notas.setTag("notas");
        notas.setHint("Notas para el cliente (opcional)");
        notas.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        notas.setBackgroundResource(R.drawable.bg_input);
        notas.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        notas.setLayoutParams(lp);
        t.addView(notas);

        LinearLayout fila = filaBotones(t);
        boton(fila, "Ver otros destinos", R.drawable.bg_boton_claro, v -> {
            todosLosDestinos = !todosLosDestinos;
            ((TextView) v).setText(todosLosDestinos ? "Solo " + solicitud.optString("destino") : "Ver otros destinos");
            pintarServicios();
        });

        contFiltros.removeAllViews();
        for (String c : CATEGORIAS) {
            TextView chip = chip(Formato.nombreCategoria(c), c == null ? categoria == null : c.equals(categoria));
            chip.setOnClickListener(v -> {
                categoria = c;
                for (int i = 0; i < contFiltros.getChildCount(); i++) {
                    String ci = CATEGORIAS[i];
                    marcarChip((TextView) contFiltros.getChildAt(i), ci == null ? categoria == null : ci.equals(categoria));
                }
                pintarServicios();
            });
            contFiltros.addView(chip);
        }
    }

    /** Igual que cantidadSugerida() de la web. */
    private int sugerida(JSONObject s) {
        String unidad = s.optString("unidad");
        if (unidad.contains("noche")) return Formato.noches(solicitud.optString("fechaInicio"), solicitud.optString("fechaFin"));
        if (unidad.contains("persona")) return solicitud.optInt("numPersonas");
        return 1;
    }

    private void pintarServicios() {
        if (solicitud == null) return;
        contLista.removeAllViews();
        String destino = Formato.normalizar(solicitud.optString("destino"));
        String texto = Formato.normalizar(etBuscar.getText().toString());
        int mostrados = 0;
        for (JSONObject s : servicios) {
            boolean elegido = elegidos.containsKey(s.optInt("idServicio"));
            if (categoria != null && !categoria.equals(s.optString("categoria"))) continue;
            boolean mismoDestino = Formato.normalizar(s.optString("destino")).equals(destino);
            if (!elegido && !todosLosDestinos && texto.isEmpty() && !mismoDestino) continue;
            if (!texto.isEmpty() && !Formato.normalizar(s.optString("nombre") + " " + s.optString("destino") + " "
                    + s.optString("proveedor")).contains(texto)) continue;
            if (++mostrados > 60) break; // con "otros destinos" la lista es enorme: se acota y se usa el buscador
            pintarServicio(s);
        }
        if (mostrados == 0) {
            vacio(contLista, "No hay servicios de este destino con ese filtro. Toca \"Ver otros destinos\" o usa el buscador.");
        }
        actualizarTotal();
    }

    private void pintarServicio(JSONObject s) {
        int id = s.optInt("idServicio");
        int cupo = s.optInt("cupoDisponible");
        LinearLayout t = tarjeta(contLista);
        tituloConEstatus(t, s.optString("nombre"), null);
        texto(t, Formato.nombreCategoria(s.optString("categoria")) + " · " + s.optString("destino") + " · " + s.optString("proveedor"), 2);
        texto(t, Formato.dinero(s.opt("precio")) + " " + s.optString("unidad") + " · " + (cupo > 0 ? cupo + " disponibles" : "Agotado")
                + " · sugerido ×" + sugerida(s), 0);

        LinearLayout fila = filaBotones(t);
        Integer cantidad = elegidos.get(id);
        if (cantidad == null) {
            TextView agregar = boton(fila, "Agregar ×" + Math.min(sugerida(s), Math.max(cupo, 1)), R.drawable.bg_boton_verde, v -> {
                elegidos.put(id, Math.max(1, Math.min(sugerida(s), cupo)));
                pintarServicios();
            });
            if (cupo <= 0) {
                agregar.setEnabled(false);
                agregar.setAlpha(0.5f);
            }
        } else {
            t.setBackground(fondo(R.color.naranja_claro, 12));
            boton(fila, "−", R.drawable.bg_boton_claro, v -> {
                if (cantidad <= 1) elegidos.remove(id); else elegidos.put(id, cantidad - 1);
                pintarServicios();
            });
            TextView n = boton(fila, "×" + cantidad + " = " + Formato.dinero(s.optDouble("precio") * cantidad), R.drawable.bg_boton_claro, null);
            n.setClickable(false);
            boton(fila, "+", R.drawable.bg_boton_claro, v -> {
                if (cantidad < cupo) elegidos.put(id, cantidad + 1);
                else mostrarMensaje(tvMensaje, "Solo quedan " + cupo + " lugares de ese servicio.", false);
                pintarServicios();
            });
            boton(fila, "Quitar", R.drawable.bg_boton_rojo, v -> {
                elegidos.remove(id);
                pintarServicios();
            });
        }
        fila.setGravity(Gravity.END);
    }

    private void actualizarTotal() {
        double total = 0;
        for (Map.Entry<Integer, Integer> e : elegidos.entrySet()) {
            for (JSONObject s : servicios) {
                if (s.optInt("idServicio") == e.getKey()) total += s.optDouble("precio") * e.getValue();
            }
        }
        btnEnviar.setVisibility(View.VISIBLE);
        btnEnviar.setText(elegidos.isEmpty() ? "Agrega servicios para cotizar"
                : "Enviar cotización · " + elegidos.size() + " servicio(s) · " + Formato.dinero(total));
        ocupado(btnEnviar, elegidos.isEmpty());
    }

    private void enviar() {
        if (elegidos.isEmpty()) return;
        try {
            JSONArray detalles = new JSONArray();
            for (Map.Entry<Integer, Integer> e : elegidos.entrySet()) {
                detalles.put(new JSONObject().put("idServicio", e.getKey()).put("cantidad", e.getValue()));
            }
            EditText notas = contResumen.findViewWithTag("notas");
            JSONObject cuerpo = new JSONObject().put("idSolicitud", idSolicitud)
                    .put("notas", notas == null ? "" : notas.getText().toString().trim()).put("detalles", detalles);
            confirmar("¿Enviar la cotización?", "El cliente la verá en \"Mis viajes\" y podrá aceptarla o rechazarla.", "Enviar", () -> {
                ocupado(btnEnviar, true);
                ApiClient.llamar(this, "POST", "/cotizaciones", cuerpo, new ApiClient.Respuesta() {
                    @Override
                    public void onExito(JSONObject datos) {
                        android.widget.Toast.makeText(CotizarActivity.this, "Cotización enviada por "
                                + Formato.dinero(datos == null ? null : datos.opt("total")) + ".", android.widget.Toast.LENGTH_LONG).show();
                        finish();
                    }

                    @Override
                    public void onError(int estado, String mensaje) {
                        ocupado(btnEnviar, false);
                        manejarError(estado, mensaje, tvMensaje);
                    }
                });
            });
        } catch (Exception e) {
            mostrarMensaje(tvMensaje, "No se pudo preparar la cotización.", false);
        }
    }
}
