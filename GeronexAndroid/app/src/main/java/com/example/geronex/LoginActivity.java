package com.example.geronex;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Inicio de sesion. Se llega aqui desde el inicio (modo invitado) o cuando una accion pide cuenta.
 * Tambien permite cambiar la direccion del servidor (laptop, emulador o VM de Azure).
 */
public class LoginActivity extends AppCompatActivity {

    private EditText etUsuario, etPassword;
    private TextView tvMensaje, btnIngresar, tvServidor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (SesionStore.haySesion(this)) { // ya habia iniciado sesion
            irAPrincipal();
            return;
        }
        setContentView(R.layout.activity_login);
        BaseActivity.respetarBarras(this);
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        etUsuario = findViewById(R.id.etUsuario);
        etPassword = findViewById(R.id.etPassword);
        tvMensaje = findViewById(R.id.tvMensaje);
        btnIngresar = findViewById(R.id.btnIngresar);
        tvServidor = findViewById(R.id.tvServidor);

        btnIngresar.setOnClickListener(v -> intentarLogin());
        findViewById(R.id.tvIrRegistro).setOnClickListener(v ->
                startActivity(new Intent(LoginActivity.this, RegisterActivity.class)));
        findViewById(R.id.btnInvitado).setOnClickListener(v -> irAPrincipal());
        tvServidor.setOnClickListener(v -> cambiarServidor());
        pintarServidor();
    }

    private void pintarServidor() {
        tvServidor.setText("Servidor: " + Config.baseUrl(this) + "  (tocar para cambiar)");
    }

    /** Para presentar con el emulador, con la VM de nginx o con la de Tomcat sin recompilar la app. */
    private void cambiarServidor() {
        EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        et.setText(Config.baseUrl(this));
        et.setSelectAllOnFocus(true);
        int p = Math.round(20 * getResources().getDisplayMetrics().density);
        android.widget.FrameLayout marco = new android.widget.FrameLayout(this);
        marco.setPadding(p, p / 2, p, 0);
        marco.addView(et);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Dirección del servidor")
                .setMessage("Termina en /api. Ejemplos:\n• http://20.69.91.86/api (Azure)\n• http://10.0.2.2:8080/api (emulador, backend en la laptop)\n• http://localhost:8080/api (teléfono por USB con adb reverse)")
                .setView(marco)
                .setNegativeButton("Cancelar", null)
                .setNeutralButton("De fábrica", (d, w) -> { Config.guardarUrl(this, null); pintarServidor(); })
                .setPositiveButton("Guardar", (d, w) -> { Config.guardarUrl(this, et.getText().toString()); pintarServidor(); })
                .show();
    }

    private void intentarLogin() {
        String usuario = etUsuario.getText().toString().trim();
        String password = etPassword.getText().toString();

        String error = Validador.validarUsuario(usuario);
        if (error == null && password.isEmpty()) {
            error = "Escribe tu contraseña.";
        }
        if (error != null) {
            mostrarError(error);
            return;
        }

        JSONObject cuerpo = new JSONObject();
        try {
            cuerpo.put("nombreUsuario", usuario);
            cuerpo.put("contrasena", password);
        } catch (JSONException e) {
            mostrarError("No se pudo preparar la solicitud.");
            return;
        }

        ocupado(true);
        ApiClient.llamar(this, "POST", "/auth/login", cuerpo, new ApiClient.Respuesta() {
            @Override
            public void onExito(JSONObject datos) {
                try {
                    SesionStore.guardar(LoginActivity.this,
                            datos.getString("token"), datos.getJSONObject("usuario"));
                    irAPrincipal();
                } catch (Exception e) {
                    ocupado(false);
                    mostrarError("Respuesta inesperada del servidor.");
                }
            }

            @Override
            public void onError(int estado, String mensaje) {
                ocupado(false);
                mostrarError(mensaje);
            }
        });
    }

    /** Al inicio, limpiando las pantallas anteriores (el invitado ya no regresa a una pantalla vieja). */
    private void irAPrincipal() {
        Intent i = new Intent(this, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }

    private void ocupado(boolean si) {
        btnIngresar.setEnabled(!si);
        btnIngresar.setAlpha(si ? 0.6f : 1f);
    }

    private void mostrarError(String mensaje) {
        tvMensaje.setText(mensaje);
        tvMensaje.setVisibility(View.VISIBLE);
    }
}
