package com.example.geronex;

import android.content.Context;

/**
 * Direccion del backend. La de fabrica sale de app/build.gradle.kts segun la variante:
 *  - debug: http://localhost:8080/api (telefono por USB con "adb reverse tcp:8080 tcp:8080")
 *  - azure: http://20.69.91.86/api (la VM de Azure)
 * En la pantalla de inicio de sesion se puede cambiar (boton "Servidor") sin recompilar:
 * por ejemplo a la VM con Tomcat o a http://10.0.2.2:8080/api para el emulador.
 */
public final class Config {

    public static final String BASE_URL = BuildConfig.BASE_URL;
    private static final String PREFS = "geronex_config";

    private Config() {
    }

    public static String baseUrl(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("url", BASE_URL);
    }

    /** null o vacio = regresar a la de fabrica. Quita la "/" final para que "/api" + "/servicios" quede bien. */
    public static void guardarUrl(Context c, String url) {
        String limpia = url == null ? "" : url.trim().replaceAll("/+$", "");
        c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("url", limpia.isEmpty() ? BASE_URL : limpia).apply();
    }
}
