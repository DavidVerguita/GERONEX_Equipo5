package com.example.geronex;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Fotos de los servicios que sube el responsable de proveedores.
 * Si el servicio no tiene foto (o no se puede descargar) se queda la ilustracion del destino.
 * Se guardan en memoria para no descargarlas otra vez al desplazarse.
 */
public final class Imagenes {

    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(16 * 1024 * 1024) {
        @Override
        protected int sizeOf(String clave, Bitmap b) {
            return b.getByteCount();
        }
    };
    private static final Handler PRINCIPAL = new Handler(Looper.getMainLooper());

    private Imagenes() {
    }

    /** ruta: la que manda la API en "imagen" (por ejemplo "/servicios/12/imagen?v=..."), o vacia. */
    public static void mostrar(ImageView iv, String ruta, String destino) {
        iv.setImageResource(Destinos.imagen(iv.getContext(), destino));
        iv.setTag(ruta);
        if (ruta == null || ruta.isEmpty() || "null".equals(ruta)) return;
        Bitmap guardada = CACHE.get(ruta);
        if (guardada != null) {
            iv.setImageBitmap(guardada);
            return;
        }
        Request pedido = new Request.Builder().url(Config.baseUrl(iv.getContext()) + ruta).build();
        ApiClient.cliente().newCall(pedido).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                // se queda la ilustracion del destino
            }

            @Override
            public void onResponse(Call call, Response r) {
                try (Response resp = r) {
                    if (!resp.isSuccessful() || resp.body() == null) return;
                    Bitmap b = BitmapFactory.decodeStream(resp.body().byteStream());
                    if (b == null) return;
                    CACHE.put(ruta, b);
                    // La vista pudo reciclarse para otro servicio mientras se descargaba
                    PRINCIPAL.post(() -> { if (ruta.equals(iv.getTag())) iv.setImageBitmap(b); });
                }
            }
        });
    }

    /** Lee la foto elegida en la galeria, la reduce a 1280 px y la regresa como JPEG (null si falla). */
    public static byte[] prepararParaSubir(Context c, android.net.Uri uri) {
        try {
            BitmapFactory.Options medidas = new BitmapFactory.Options();
            medidas.inJustDecodeBounds = true;
            try (InputStream in = c.getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, medidas);
            }
            int lado = Math.max(medidas.outWidth, medidas.outHeight);
            BitmapFactory.Options opciones = new BitmapFactory.Options();
            opciones.inSampleSize = 1;
            while (lado / (opciones.inSampleSize * 2) >= 1280) opciones.inSampleSize *= 2;
            Bitmap b;
            try (InputStream in = c.getContentResolver().openInputStream(uri)) {
                b = BitmapFactory.decodeStream(in, null, opciones);
            }
            if (b == null) return null;
            float escala = Math.min(1f, 1280f / Math.max(b.getWidth(), b.getHeight()));
            if (escala < 1f) {
                b = Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * escala), Math.round(b.getHeight() * escala), true);
            }
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.JPEG, 85, salida);
            return salida.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }
}
