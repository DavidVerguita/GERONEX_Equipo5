package com.example.geronex;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Bandeja de solicitudes de viaje (GET /solicitudes), como agente.html en la web.
 * El AGENTE arma la cotizacion de las NUEVAS; supervisor, administrador y auditor solo consultan.
 */
public class SolicitudesActivity extends BaseActivity {

    private static final String[][] FILTROS = {
            {"NUEVA", "Por cotizar"}, {"COTIZADA", "Cotizadas"}, {"ACEPTADA", "Aceptadas"}, {"", "Todas"}};

    private final List<JSONObject> solicitudes = new ArrayList<>();
    private String filtro = "NUEVA";
    private boolean esAgente;
    private EditText etBuscar;
    private LinearLayout contFiltros, contResumen, contLista;
    private TextView tvMensaje;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!exigirRol("AGENTE", "SUPERVISOR", "ADMINISTRADOR", "AUDITOR")) return;
        setContentView(R.layout.activity_lista);
        esAgente = esRol("AGENTE");
        configurarEncabezado(esAgente ? "Bandeja de solicitudes" : "Solicitudes de viaje");
        etBuscar = findViewById(R.id.etBuscar);
        etBuscar.setHint("Buscar por destino o cliente");
        contFiltros = findViewById(R.id.contFiltros);
        contResumen = findViewById(R.id.contResumen);
        contLista = findViewById(R.id.contLista);
        tvMensaje = findViewById(R.id.tvMensaje);
        alEscribir(etBuscar, this::pintar);
    }

    @Override
    protected int segundosRefresco() {
        return 15; // como la web: consulta la API cada cierto tiempo
    }

    @Override
    protected void cargar() {
        if (contLista == null) return;
        cargando(true);
        ApiClient.llamarLista(this, "GET", "/solicitudes", null, new ApiClient.RespuestaLista() {
            @Override
            public void onExito(JSONArray lista) {
                cargando(false);
                solicitudes.clear();
                for (int i = 0; i < lista.length(); i++) solicitudes.add(lista.optJSONObject(i));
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

    private int contar(String estatus) {
        int n = 0;
        for (JSONObject s : solicitudes) if (estatus.isEmpty() || estatus.equals(s.optString("estatus"))) n++;
        return n;
    }

    private void pintar() {
        resumen(contResumen, new String[][]{
                {String.valueOf(contar("NUEVA")), "Por cotizar"},
                {String.valueOf(contar("COTIZADA")), "Esperan al cliente"},
                {String.valueOf(contar("ACEPTADA")), "Aceptadas"},
                {String.valueOf(solicitudes.size()), "Solicitudes en total"}});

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
        for (JSONObject s : solicitudes) {
            if (!filtro.isEmpty() && !filtro.equals(s.optString("estatus"))) continue;
            if (!texto.isEmpty() && !Formato.normalizar(s.optString("destino") + " " + Formato.texto(s, "clienteNombre")
                    + " " + s.optString("clienteUsuario")).contains(texto)) continue;
            pintarSolicitud(s);
            mostradas++;
        }
        if (mostradas == 0) {
            vacio(contLista, "NUEVA".equals(filtro) ? "No hay solicitudes por cotizar. La lista se actualiza sola." : "No hay solicitudes con esos filtros.");
        }
    }

    private void pintarSolicitud(JSONObject s) {
        LinearLayout t = tarjeta(contLista);
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(90)));
        imagenDestino(iv, s.optString("destino"));
        t.addView(iv);
        tituloConEstatus(t, "#" + s.optInt("idSolicitud") + " · " + s.optString("destino"), s.optString("estatus"));
        String cliente = Formato.texto(s, "clienteNombre");
        texto(t, "Cliente: " + (cliente.isEmpty() ? s.optString("clienteUsuario") : cliente) + " (" + s.optString("clienteCorreo") + ")", 2);
        String inicio = s.optString("fechaInicio"), fin = s.optString("fechaFin");
        texto(t, Formato.fecha(inicio) + " al " + Formato.fecha(fin) + " · " + Formato.noches(inicio, fin) + " noches · "
                + s.optInt("numPersonas") + " persona(s)", 0);
        String presupuesto = Formato.texto(s, "presupuesto");
        texto(t, "Presupuesto: " + (presupuesto.isEmpty() ? "sin definir" : Formato.dinero(presupuesto)), 0);
        String necesidades = Formato.texto(s, "necesidades");
        if (!necesidades.isEmpty()) texto(t, "“" + necesidades + "”", 2);

        // Ultima cotizacion (si hay)
        JSONArray cotizaciones = s.optJSONArray("cotizaciones");
        if (cotizaciones != null && cotizaciones.length() > 0) {
            JSONObject c = cotizaciones.optJSONObject(cotizaciones.length() - 1);
            String linea = "Cotización de " + c.optString("agente") + ": " + Formato.dinero(c.opt("total")) + " · "
                    + Formato.textoEstatus(c.optString("estatus"));
            if (!Formato.texto(c, "folio").isEmpty()) {
                linea += " · Folio " + c.optString("folio") + " (" + Formato.textoEstatus(c.optString("estatusReservacion")) + ")";
            }
            texto(t, linea, 2);
        }

        int faltan = Formato.diasPara(inicio);
        if ("NUEVA".equals(s.optString("estatus"))) {
            if (faltan <= 0) {
                TextView aviso = texto(t, "La fecha del viaje ya llegó: no se puede cotizar.", 0);
                aviso.setTextColor(getColor(R.color.rojo_oscuro));
            } else if (esAgente) {
                LinearLayout fila = filaBotones(t);
                boton(fila, "Armar cotización", R.drawable.bg_boton_verde, v -> {
                    Intent i = new Intent(this, CotizarActivity.class);
                    i.putExtra(CotizarActivity.EXTRA_ID, s.optInt("idSolicitud"));
                    startActivity(i);
                });
            }
        }
    }
}
