package com.example.geronex;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Bandeja de reservaciones (GET /reservaciones), como reservaciones.html en la web:
 * cupo de cada servicio, confirmar (descuenta el cupo) o rechazar con motivo.
 * Validan el RESPONSABLE_RESERVACIONES y el SUPERVISOR; administrador y auditor solo consultan.
 */
public class ValidarReservacionesActivity extends BaseActivity {

    private static final String[][] FILTROS = {
            {"POR_VALIDAR", "Por validar"}, {"CONFIRMADA", "Confirmadas"}, {"RECHAZADA", "Rechazadas"},
            {"CANCELADA", "Canceladas"}, {"", "Todas"}};
    private static final String[] MOTIVOS = {
            "El hotel no tiene habitaciones para esas fechas", "El vuelo ya no tiene lugares",
            "El proveedor no confirmó la disponibilidad", "Cambio de precio del proveedor"};

    private final List<JSONObject> reservaciones = new ArrayList<>();
    private final Map<Integer, Integer> cupos = new HashMap<>();
    private String filtro = "POR_VALIDAR";
    private boolean puedeValidar;
    private EditText etBuscar;
    private LinearLayout contFiltros, contResumen, contLista;
    private TextView tvMensaje;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!exigirRol("RESPONSABLE_RESERVACIONES", "SUPERVISOR", "ADMINISTRADOR", "AUDITOR")) return;
        setContentView(R.layout.activity_lista);
        puedeValidar = esRol("RESPONSABLE_RESERVACIONES", "SUPERVISOR");
        configurarEncabezado(puedeValidar ? "Validar reservaciones" : "Reservaciones");
        etBuscar = findViewById(R.id.etBuscar);
        etBuscar.setHint("Buscar por folio, cliente o destino");
        contFiltros = findViewById(R.id.contFiltros);
        contResumen = findViewById(R.id.contResumen);
        contLista = findViewById(R.id.contLista);
        tvMensaje = findViewById(R.id.tvMensaje);
        alEscribir(etBuscar, this::pintar);
    }

    @Override
    protected int segundosRefresco() {
        return 15;
    }

    @Override
    protected void cargar() {
        if (contLista == null) return;
        cargando(true);
        ApiClient.llamarLista(this, "GET", "/servicios", null, new ApiClient.RespuestaLista() {
            @Override
            public void onExito(JSONArray lista) {
                cupos.clear();
                for (int i = 0; i < lista.length(); i++) {
                    JSONObject s = lista.optJSONObject(i);
                    cupos.put(s.optInt("idServicio"), s.optInt("cupoDisponible"));
                }
                ApiClient.llamarLista(ValidarReservacionesActivity.this, "GET", "/reservaciones", null, new ApiClient.RespuestaLista() {
                    @Override
                    public void onExito(JSONArray lista) {
                        cargando(false);
                        reservaciones.clear();
                        for (int i = 0; i < lista.length(); i++) reservaciones.add(lista.optJSONObject(i));
                        tvMensaje.setVisibility(View.GONE);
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

    private int contar(String estatus) {
        int n = 0;
        for (JSONObject r : reservaciones) if (estatus.isEmpty() || estatus.equals(r.optString("estatus"))) n++;
        return n;
    }

    private void pintar() {
        double vendido = 0;
        for (JSONObject r : reservaciones) if ("CONFIRMADA".equals(r.optString("estatus"))) vendido += r.optDouble("total", 0);
        resumen(contResumen, new String[][]{
                {String.valueOf(contar("POR_VALIDAR")), "Por validar"},
                {String.valueOf(contar("CONFIRMADA")), "Confirmadas"},
                {Formato.dinero(vendido), "Vendido (confirmadas)"},
                {String.valueOf(contar("RECHAZADA")), "Rechazadas"}});

        contFiltros.removeAllViews();
        for (String[] f : FILTROS) {
            TextView c = chip(f[1] + "  " + contar(f[0]), f[0].equals(filtro));
            c.setOnClickListener(v -> {
                filtro = f[0];
                pintar();
            });
            contFiltros.addView(c);
        }

        contLista.removeAllViews();
        String texto = Formato.normalizar(etBuscar.getText().toString());
        int mostradas = 0;
        for (JSONObject r : reservaciones) {
            if (!filtro.isEmpty() && !filtro.equals(r.optString("estatus"))) continue;
            if (!texto.isEmpty() && !Formato.normalizar(r.optString("folio") + " " + Formato.texto(r, "clienteNombre") + " "
                    + r.optString("clienteUsuario") + " " + r.optString("destino") + " " + r.optString("agente")).contains(texto)) continue;
            pintarReservacion(r);
            mostradas++;
        }
        if (mostradas == 0) vacio(contLista, "No hay reservaciones con esos filtros. La lista se actualiza sola.");
    }

    private void pintarReservacion(JSONObject r) {
        boolean porValidar = "POR_VALIDAR".equals(r.optString("estatus"));
        LinearLayout t = tarjeta(contLista);
        tituloConEstatus(t, r.optString("folio") + " · " + r.optString("destino"), r.optString("estatus"));
        String cliente = Formato.texto(r, "clienteNombre");
        texto(t, "Cliente " + (cliente.isEmpty() ? r.optString("clienteUsuario") : cliente) + " · Agente " + r.optString("agente"), 2);
        String inicio = r.optString("fechaInicio");
        int faltan = Formato.diasPara(inicio);
        texto(t, Formato.fecha(inicio) + " al " + Formato.fecha(r.optString("fechaFin")) + " · " + r.optInt("numPersonas") + " pers."
                + (porValidar && faltan >= 0 ? " · el viaje es en " + faltan + " día(s)" : ""), 0);

        // Servicios con su cupo: igual que la columna "Disponibilidad" de la web
        boolean todoAlcanza = true;
        JSONArray detalles = r.optJSONArray("detalles");
        for (int i = 0; detalles != null && i < detalles.length(); i++) {
            JSONObject d = detalles.optJSONObject(i);
            Integer cupo = cupos.get(d.optInt("idServicio"));
            int disponibles = cupo == null ? 0 : cupo;
            boolean alcanza = disponibles >= d.optInt("cantidad");
            todoAlcanza &= alcanza;
            TextView linea = texto(t, "• " + d.optString("servicio") + " ×" + d.optInt("cantidad") + " · " + Formato.dinero(d.opt("subtotal"))
                    + (porValidar ? (alcanza ? "  ✔ " + disponibles + " disp." : "  ✖ solo " + disponibles + " disp.") : ""), 0);
            if (porValidar && !alcanza) linea.setTextColor(getColor(R.color.rojo_oscuro));
        }
        texto(t, "Total " + Formato.dinero(r.opt("total")), 1);
        if (!Formato.texto(r, "motivoRechazo").isEmpty()) {
            texto(t, "Motivo: " + r.optString("motivoRechazo"), 0).setTextColor(getColor(R.color.rojo_oscuro));
        }
        if ("CANCELADA".equals(r.optString("estatus"))) {
            texto(t, "Cancelada por el cliente · Cargo " + Formato.dinero(r.opt("cargoCancelacion")), 0).setTextColor(getColor(R.color.rojo_oscuro));
        }

        LinearLayout fila = filaBotones(t);
        boton(fila, "Comprobante", R.drawable.bg_boton_claro, v -> {
            Intent i = new Intent(this, ComprobanteActivity.class);
            i.putExtra(ComprobanteActivity.EXTRA_ID, r.optInt("idReservacion"));
            startActivity(i);
        });
        if (porValidar && puedeValidar) {
            boolean vencida = faltan <= 0; // el backend no deja confirmar un viaje cuya fecha ya llego
            if (!todoAlcanza) texto(t, "Algún servicio no tiene cupo suficiente: lo correcto es rechazarla.", 2);
            if (vencida) texto(t, "La fecha del viaje ya llegó: no se puede confirmar.", 2);
            boton(fila, "Rechazar", R.drawable.bg_boton_rojo, v -> rechazar(r));
            TextView confirmar = boton(fila, "Confirmar", R.drawable.bg_boton_verde, v -> confirmarReservacion(r));
            if (!todoAlcanza || vencida) {
                confirmar.setEnabled(false);
                confirmar.setAlpha(0.5f);
            }
        }
    }

    private void confirmarReservacion(JSONObject r) {
        confirmar("¿Confirmar " + r.optString("folio") + "?", "Se descontará el cupo de cada servicio y el cliente verá su viaje confirmado.", "Confirmar",
                () -> enviar("/reservaciones/" + r.optInt("idReservacion") + "/confirmar", null, "Reservación confirmada. Se descontó la disponibilidad."));
    }

    private void rechazar(JSONObject r) {
        EditText et = new EditText(this);
        et.setHint("Motivo del rechazo");
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        LinearLayout caja = new LinearLayout(this);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.addView(et);
        LinearLayout motivos = new LinearLayout(this);
        motivos.setOrientation(LinearLayout.VERTICAL);
        for (String m : MOTIVOS) {
            TextView c = chip(m, false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(6);
            c.setLayoutParams(lp);
            c.setTextSize(12);
            c.setOnClickListener(v -> et.setText(m));
            motivos.addView(c);
        }
        caja.addView(motivos);
        FrameLayout marco = new FrameLayout(this);
        marco.setPadding(dp(20), dp(4), dp(20), 0);
        marco.addView(caja);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Rechazar " + r.optString("folio"))
                .setMessage("El cliente verá este motivo y la solicitud regresará al agente para otra propuesta.")
                .setView(marco)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Rechazar", (d, w) -> {
                    String motivo = et.getText().toString().trim();
                    if (motivo.isEmpty()) {
                        mostrarMensaje(tvMensaje, "Escribe o elige el motivo del rechazo.", false);
                        return;
                    }
                    try {
                        enviar("/reservaciones/" + r.optInt("idReservacion") + "/rechazar", new JSONObject().put("motivo", motivo),
                                "Reservación rechazada. La solicitud regresó al agente.");
                    } catch (Exception ignorada) {
                        // JSONObject.put con texto no falla
                    }
                })
                .show();
    }

    private void enviar(String ruta, JSONObject cuerpo, String exito) {
        cargando(true);
        ApiClient.llamar(this, "POST", ruta, cuerpo, new ApiClient.Respuesta() {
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
        });
    }
}
