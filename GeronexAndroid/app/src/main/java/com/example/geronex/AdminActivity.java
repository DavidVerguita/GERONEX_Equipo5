package com.example.geronex;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Administracion de cuentas (solo ADMINISTRADOR), como admin.html en la web:
 * crear cuentas de cualquier rol (con rol AGENTE tambien se da de alta como agente)
 * y activar, desactivar o bloquear cuentas.
 */
public class AdminActivity extends BaseActivity {

    private static final String[] ROLES = {"AGENTE", "RESPONSABLE_RESERVACIONES", "SUPERVISOR", "RESPONSABLE_PROVEEDORES",
            "AUDITOR", "ADMINISTRADOR", "CLIENTE"};
    private static final String[] ESTATUS = {"ACTIVO", "INACTIVO", "BLOQUEADO"};

    private final List<JSONObject> cuentas = new ArrayList<>();
    private String filtroRol = "";
    private int yo;
    private EditText etBuscar;
    private LinearLayout contFiltros, contResumen, contLista;
    private TextView tvMensaje;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!exigirRol("ADMINISTRADOR")) return;
        setContentView(R.layout.activity_lista);
        configurarEncabezado("Cuentas y usuarios");
        JSONObject u = SesionStore.obtenerUsuario(this);
        yo = u == null ? -1 : u.optInt("idUsuario");
        etBuscar = findViewById(R.id.etBuscar);
        etBuscar.setHint("Buscar por usuario, nombre o correo");
        contFiltros = findViewById(R.id.contFiltros);
        contResumen = findViewById(R.id.contResumen);
        contLista = findViewById(R.id.contLista);
        tvMensaje = findViewById(R.id.tvMensaje);
        TextView btnCrear = findViewById(R.id.btnAccion);
        btnCrear.setText("＋  Crear cuenta");
        btnCrear.setVisibility(View.VISIBLE);
        btnCrear.setOnClickListener(v -> crearCuenta());
        alEscribir(etBuscar, this::pintar);
    }

    @Override
    protected void cargar() {
        if (contLista == null) return;
        cargando(true);
        ApiClient.llamarLista(this, "GET", "/admin/usuarios", null, new ApiClient.RespuestaLista() {
            @Override
            public void onExito(JSONArray lista) {
                cargando(false);
                cuentas.clear();
                for (int i = 0; i < lista.length(); i++) cuentas.add(lista.optJSONObject(i));
                pintar();
            }

            @Override
            public void onError(int estado, String mensaje) {
                cargando(false);
                manejarError(estado, mensaje, tvMensaje);
            }
        });
    }

    private int contar(String campo, String valor) {
        int n = 0;
        for (JSONObject c : cuentas) if (valor.isEmpty() || valor.equals(c.optString(campo))) n++;
        return n;
    }

    private void pintar() {
        resumen(contResumen, new String[][]{
                {String.valueOf(cuentas.size()), "Cuentas registradas"},
                {String.valueOf(contar("rol", "CLIENTE")), "Clientes"},
                {String.valueOf(cuentas.size() - contar("rol", "CLIENTE")), "Empleados"},
                {String.valueOf(cuentas.size() - contar("estatus", "ACTIVO")), "Inactivas o bloqueadas"}});

        contFiltros.removeAllViews();
        String[] filtros = new String[ROLES.length + 1];
        filtros[0] = "";
        System.arraycopy(ROLES, 0, filtros, 1, ROLES.length);
        for (String r : filtros) {
            TextView c = chip((r.isEmpty() ? "Todas" : Formato.nombreRol(r)) + "  " + contar("rol", r), r.equals(filtroRol));
            c.setOnClickListener(v -> {
                filtroRol = r;
                pintar();
            });
            contFiltros.addView(c);
        }

        contLista.removeAllViews();
        String texto = Formato.normalizar(etBuscar.getText().toString());
        int mostradas = 0;
        for (JSONObject c : cuentas) {
            if (!filtroRol.isEmpty() && !filtroRol.equals(c.optString("rol"))) continue;
            if (!texto.isEmpty() && !Formato.normalizar(c.optString("nombreUsuario") + " " + Formato.texto(c, "nombre") + " "
                    + c.optString("correo")).contains(texto)) continue;
            LinearLayout t = tarjeta(contLista);
            tituloConEstatus(t, c.optString("nombreUsuario") + (c.optInt("idUsuario") == yo ? " (tú)" : ""), c.optString("estatus"));
            texto(t, Formato.texto(c, "nombre"), 0);
            texto(t, Formato.nombreRol(c.optString("rol")) + " · " + c.optString("correo") + " · alta " + Formato.fecha(c.optString("fechaCreacion")), 2);
            if (c.optInt("idUsuario") != yo) { // el admin no puede cambiar su propio estatus
                LinearLayout fila = filaBotones(t);
                boton(fila, "Cambiar estatus", R.drawable.bg_boton_claro, v -> cambiarEstatus(c));
            }
            mostradas++;
        }
        if (mostradas == 0) vacio(contLista, "Ninguna cuenta coincide con los filtros.");
    }

    private void cambiarEstatus(JSONObject c) {
        String[] textos = new String[ESTATUS.length];
        int actual = 0;
        for (int i = 0; i < ESTATUS.length; i++) {
            textos[i] = Formato.textoEstatus(ESTATUS[i]);
            if (ESTATUS[i].equals(c.optString("estatus"))) actual = i;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("Estatus de " + c.optString("nombreUsuario"))
                .setSingleChoiceItems(textos, actual, (d, i) -> {
                    d.dismiss();
                    try {
                        ApiClient.llamar(this, "PATCH", "/admin/usuarios/" + c.optInt("idUsuario") + "/estatus",
                                new JSONObject().put("estatus", ESTATUS[i]), respuesta("La cuenta ahora está " + textos[i].toLowerCase() + "."));
                    } catch (Exception ignorada) {
                        // JSONObject.put con texto no falla
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void crearCuenta() {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        Spinner spRol = new Spinner(this);
        String[] nombres = new String[ROLES.length];
        for (int i = 0; i < ROLES.length; i++) nombres[i] = Formato.nombreRol(ROLES[i]);
        spRol.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, nombres));
        f.addView(spRol);
        EditText usuario = campo(f, "Usuario (máx. 15)", InputType.TYPE_CLASS_TEXT);
        EditText nombre = campo(f, "Nombre completo", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        EditText correo = campo(f, "Correo", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText pass = campo(f, "Contraseña inicial (8 a 50)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText tel = campo(f, "Teléfono (solo agentes, 10 dígitos)", InputType.TYPE_CLASS_PHONE);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        FrameLayout marco = new FrameLayout(this);
        marco.setPadding(dp(20), dp(8), dp(20), 0);
        marco.addView(f);
        scroll.addView(marco);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Crear cuenta")
                .setView(scroll)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Crear", (d, w) -> {
                    try {
                        String rol = ROLES[spRol.getSelectedItemPosition()];
                        JSONObject cuerpo = new JSONObject()
                                .put("nombreUsuario", usuario.getText().toString().trim())
                                .put("nombre", nombre.getText().toString().trim())
                                .put("correo", correo.getText().toString().trim())
                                .put("contrasena", pass.getText().toString())
                                .put("rol", rol)
                                .put("telefono", "AGENTE".equals(rol) ? tel.getText().toString().trim() : "");
                        ApiClient.llamar(this, "POST", "/admin/usuarios", cuerpo,
                                respuesta("Cuenta \"" + usuario.getText().toString().trim() + "\" creada como " + Formato.nombreRol(rol) + "."));
                    } catch (Exception ignorada) {
                        // JSONObject.put con texto no falla
                    }
                })
                .show();
    }

    private EditText campo(LinearLayout padre, String pista, int tipo) {
        EditText et = new EditText(this);
        et.setHint(pista);
        et.setInputType(tipo);
        padre.addView(et);
        return et;
    }

    /** El backend valida todo (usuario repetido, correo, contraseña): aqui solo se muestra su mensaje. */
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
