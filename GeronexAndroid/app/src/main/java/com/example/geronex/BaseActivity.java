package com.example.geronex;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONObject;

/**
 * Base de las pantallas del cliente: sesion, encabezado, etiquetas de estatus, filtros (chips),
 * dialogos de confirmacion y actualizacion automatica (consulta la API cada cierto tiempo, como la web).
 */
public abstract class BaseActivity extends AppCompatActivity {

    private final Handler temporizador = new Handler(Looper.getMainLooper());
    private final Runnable refrescar = new Runnable() {
        @Override
        public void run() {
            cargar();
            temporizador.postDelayed(this, segundosRefresco() * 1000L);
        }
    };

    /** Vuelve a pedir los datos a la API. Se llama al abrir y al regresar a la pantalla. */
    protected void cargar() {
    }

    /** Cada cuantos segundos se actualiza sola la pantalla (0 = nunca). */
    protected int segundosRefresco() {
        return 0;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }
    }

    @Override
    protected void onPostCreate(Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
        respetarBarras(this); // aqui ya se llamo a setContentView en el onCreate de cada pantalla
    }

    /**
     * Android 15+ dibuja la app debajo de la barra de estado y de navegacion: se deja ese espacio
     * libre (en azul marino, como los encabezados) y tambien el del teclado cuando aparece.
     */
    static void respetarBarras(android.app.Activity a) {
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(a.getWindow(), false);
        a.getWindow().getDecorView().setBackgroundColor(a.getColor(R.color.azul_marino));
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(a.findViewById(android.R.id.content), (v, insets) -> {
            androidx.core.graphics.Insets b = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars()
                    | androidx.core.view.WindowInsetsCompat.Type.displayCutout() | androidx.core.view.WindowInsetsCompat.Type.ime());
            v.setPadding(b.left, b.top, b.right, b.bottom);
            return androidx.core.view.WindowInsetsCompat.CONSUMED;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isFinishing()) {
            cargar();
            if (segundosRefresco() > 0) {
                temporizador.postDelayed(refrescar, segundosRefresco() * 1000L);
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        temporizador.removeCallbacks(refrescar);
    }

    // ------------------------------------------------------------------ sesion

    /** Pantallas del cliente. */
    protected boolean exigirCliente() {
        return exigirRol("CLIENTE");
    }

    /**
     * Protege una pantalla igual que requerirRol() en la web: sin sesion manda al login;
     * con un rol que no esta en la lista avisa y cierra. Regresa false si ya se redirigio.
     */
    protected boolean exigirRol(String... roles) {
        if (!SesionStore.haySesion(this)) {
            Toast.makeText(this, "Inicia sesión para continuar.", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return false;
        }
        String rol = rol();
        for (String r : roles) {
            if (r.equals(rol)) return true;
        }
        Toast.makeText(this, "Tu cuenta (" + Formato.nombreRol(rol) + ") no tiene acceso a esta sección.", Toast.LENGTH_LONG).show();
        finish();
        return false;
    }

    /** Rol de la sesion actual, o "" si no hay sesion (invitado). */
    protected String rol() {
        JSONObject u = SesionStore.obtenerUsuario(this);
        return u == null || !SesionStore.haySesion(this) ? "" : u.optString("rol", "");
    }

    protected boolean esRol(String... roles) {
        String r = rol();
        for (String x : roles) if (x.equals(r)) return true;
        return false;
    }

    protected void irALogin() {
        SesionStore.cerrar(this);
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    /** 401 = sesion vencida: al login. Cualquier otro error se muestra. */
    protected void manejarError(int estado, String mensaje, TextView destino) {
        if (estado == 401) {
            Toast.makeText(this, "Tu sesión venció. Inicia sesión de nuevo.", Toast.LENGTH_LONG).show();
            irALogin();
            return;
        }
        if (destino != null) {
            mostrarMensaje(destino, mensaje, false);
        } else {
            Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show();
        }
    }

    protected void mostrarMensaje(TextView destino, String texto, boolean exito) {
        destino.setText(texto);
        destino.setTextColor(getColor(exito ? R.color.verde : R.color.rojo_oscuro));
        destino.setBackground(fondo(exito ? R.color.verde_claro : R.color.rojo_claro, 10));
        destino.setVisibility(View.VISIBLE);
    }

    // ------------------------------------------------------------------ encabezado y carga

    /** Usa el include encabezado.xml: flecha para volver y titulo. */
    protected void configurarEncabezado(String titulo) {
        TextView tv = findViewById(R.id.tvTitulo);
        if (tv != null) {
            tv.setText(titulo);
        }
        View volver = findViewById(R.id.btnVolver);
        if (volver != null) {
            volver.setOnClickListener(v -> finish());
        }
    }

    protected void cargando(boolean si) {
        View p = findViewById(R.id.progreso);
        if (p != null) {
            p.setVisibility(si ? View.VISIBLE : View.GONE);
        }
    }

    protected void ocupado(View boton, boolean si) {
        boton.setEnabled(!si);
        boton.setAlpha(si ? 0.6f : 1f);
    }

    // ------------------------------------------------------------------ piezas visuales

    protected int dp(int valor) {
        return Math.round(valor * getResources().getDisplayMetrics().density);
    }

    /** Rectangulo redondeado de un color (para etiquetas y avisos). */
    protected GradientDrawable fondo(int colorRes, int radioDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(getColor(colorRes));
        g.setCornerRadius(dp(radioDp));
        return g;
    }

    /** Pinta un TextView como la etiqueta de color de un estatus. */
    protected void badge(TextView tv, String estatus) {
        int[] colores = Formato.coloresEstatus(estatus);
        tv.setText(Formato.textoEstatus(estatus));
        tv.setTextColor(getColor(colores[1]));
        tv.setBackground(fondo(colores[0], 20));
        tv.setPadding(dp(10), dp(3), dp(10), dp(3));
        tv.setTextSize(12);
        tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
    }

    /** Crea un filtro (chip) para una fila horizontal. */
    protected TextView chip(String texto, boolean activo) {
        TextView c = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(dp(8));
        c.setLayoutParams(lp);
        c.setText(texto);
        c.setTextSize(14);
        c.setPadding(dp(14), dp(8), dp(14), dp(8));
        c.setClickable(true);
        c.setFocusable(true);
        marcarChip(c, activo);
        return c;
    }

    protected void marcarChip(TextView c, boolean activo) {
        c.setBackgroundResource(activo ? R.drawable.bg_chip_activo : R.drawable.bg_chip);
        c.setTextColor(getColor(activo ? R.color.white : R.color.azul_grisaceo));
    }

    /** Imagen del destino con esquinas redondeadas. */
    protected void imagenDestino(ImageView iv, String destino) {
        iv.setImageResource(Destinos.imagen(this, destino));
        iv.setBackgroundResource(R.drawable.bg_imagen);
        iv.setClipToOutline(true);
    }

    /** Foto del servicio si el responsable de proveedores subio una; si no, la ilustracion del destino. */
    protected void fotoServicio(ImageView iv, JSONObject servicio) {
        imagenDestino(iv, servicio.optString("destino"));
        Imagenes.mostrar(iv, Formato.texto(servicio, "imagen"), servicio.optString("destino"));
    }

    // ------------------------------------------------------------------ piezas para pantallas de lista

    /** Tarjeta blanca (como .panel de la web) que se agrega a un contenedor vertical. */
    protected LinearLayout tarjeta(LinearLayout contenedor) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setBackgroundResource(R.drawable.bg_card);
        t.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        t.setLayoutParams(lp);
        contenedor.addView(t);
        return t;
    }

    /** Texto dentro de una tarjeta. estilo: 0 normal, 1 titulo, 2 secundario (gris). */
    protected TextView texto(LinearLayout padre, String valor, int estilo) {
        TextView tv = new TextView(this);
        tv.setText(valor);
        tv.setTextSize(estilo == 1 ? 17 : estilo == 2 ? 13 : 14);
        tv.setTextColor(getColor(estilo == 2 ? R.color.gris : R.color.azul_marino));
        if (estilo == 1) tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        tv.setPadding(0, dp(2), 0, dp(2));
        padre.addView(tv);
        return tv;
    }

    /** Titulo a la izquierda y etiqueta de estatus a la derecha. */
    protected void tituloConEstatus(LinearLayout padre, String titulo, String estatus) {
        LinearLayout fila = new LinearLayout(this);
        fila.setOrientation(LinearLayout.HORIZONTAL);
        fila.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView t = new TextView(this);
        t.setText(titulo);
        t.setTextSize(17);
        t.setTextColor(getColor(R.color.azul_marino));
        t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        fila.addView(t);
        if (estatus != null) {
            TextView b = new TextView(this);
            badge(b, estatus);
            fila.addView(b);
        }
        padre.addView(fila);
    }

    /** Fila de botones al pie de una tarjeta. */
    protected LinearLayout filaBotones(LinearLayout padre) {
        LinearLayout fila = new LinearLayout(this);
        fila.setOrientation(LinearLayout.HORIZONTAL);
        fila.setGravity(android.view.Gravity.END);
        fila.setPadding(0, dp(8), 0, 0);
        padre.addView(fila);
        return fila;
    }

    /** Boton chico. fondoRes: bg_boton_verde, bg_boton_rojo, bg_boton_azul, bg_boton_claro... */
    protected TextView boton(LinearLayout fila, String texto, int fondoRes, View.OnClickListener accion) {
        TextView b = new TextView(this);
        b.setText(texto);
        b.setTextSize(14);
        b.setTypeface(b.getTypeface(), android.graphics.Typeface.BOLD);
        b.setTextColor(getColor(fondoRes == R.drawable.bg_boton_claro || fondoRes == R.drawable.bg_boton_naranja ? R.color.azul_marino : R.color.white));
        b.setBackgroundResource(fondoRes);
        b.setGravity(android.view.Gravity.CENTER);
        b.setPadding(dp(14), dp(9), dp(14), dp(9));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginStart(dp(8));
        b.setLayoutParams(lp);
        b.setClickable(true);
        b.setFocusable(true);
        b.setOnClickListener(accion);
        fila.addView(b);
        return b;
    }

    /** Tarjetas de resumen (numero grande + texto), como htmlResumen() en la web. datos: {valor, texto} */
    protected void resumen(LinearLayout contenedor, String[][] datos) {
        contenedor.removeAllViews();
        LinearLayout fila = null;
        for (int i = 0; i < datos.length; i++) {
            if (i % 2 == 0) {
                fila = new LinearLayout(this);
                fila.setOrientation(LinearLayout.HORIZONTAL);
                contenedor.addView(fila);
            }
            LinearLayout k = new LinearLayout(this);
            k.setOrientation(LinearLayout.VERTICAL);
            k.setBackgroundResource(R.drawable.bg_card);
            k.setPadding(dp(12), dp(10), dp(12), dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(i % 2 == 0 ? 0 : dp(5), dp(8), i % 2 == 0 ? dp(5) : 0, 0);
            k.setLayoutParams(lp);
            TextView n = new TextView(this);
            n.setText(datos[i][0]);
            n.setTextSize(22);
            n.setTypeface(n.getTypeface(), android.graphics.Typeface.BOLD);
            n.setTextColor(getColor(i % 4 == 0 ? R.color.azul_marino : i % 4 == 1 ? R.color.naranja : i % 4 == 2 ? R.color.verde : R.color.rojo));
            k.addView(n);
            TextView t = new TextView(this);
            t.setText(datos[i][1]);
            t.setTextSize(12);
            t.setTextColor(getColor(R.color.gris));
            k.addView(t);
            fila.addView(k);
        }
    }

    /** Aviso gris cuando una lista queda vacia. */
    protected void vacio(LinearLayout contenedor, String texto) {
        TextView tv = new TextView(this);
        tv.setText(texto);
        tv.setTextColor(getColor(R.color.gris));
        tv.setGravity(android.view.Gravity.CENTER);
        tv.setPadding(dp(16), dp(28), dp(16), dp(28));
        tv.setBackground(fondo(R.color.white, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        tv.setLayoutParams(lp);
        contenedor.addView(tv);
    }

    /** Llama a alCambiar cada vez que se escribe en el buscador. */
    protected void alEscribir(android.widget.EditText et, Runnable alCambiar) {
        et.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
                alCambiar.run();
            }
        });
    }

    /** Fila "etiqueta: valor" para fichas de datos. */
    protected View filaDato(String etiqueta, String valor) {
        LinearLayout fila = new LinearLayout(this);
        fila.setOrientation(LinearLayout.HORIZONTAL);
        fila.setPadding(0, dp(4), 0, dp(4));
        TextView e = new TextView(this);
        e.setText(etiqueta);
        e.setTextColor(getColor(R.color.gris));
        e.setTextSize(13);
        e.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = new TextView(this);
        v.setText(valor);
        v.setTextColor(getColor(R.color.azul_marino));
        v.setTextSize(14);
        v.setTypeface(v.getTypeface(), android.graphics.Typeface.BOLD);
        v.setGravity(android.view.Gravity.END);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f));
        fila.addView(e);
        fila.addView(v);
        return fila;
    }

    /** Dialogo "¿Seguro?" con el estilo de Material. */
    protected void confirmar(String titulo, String mensaje, String textoSi, Runnable alAceptar) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(titulo)
                .setMessage(mensaje)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton(textoSi, (d, w) -> alAceptar.run())
                .show();
    }
}
