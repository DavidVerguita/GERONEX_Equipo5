package com.example.geronex;

/**
 * Ilustracion de cada destino (las mismas de la web, en formato vectorial de Android).
 * El archivo se llama dest_<destino sin acentos>: "Ciudad de Panamá" -> dest_ciudad_de_panama.
 */
public final class Destinos {

    private Destinos() {
    }

    public static int imagen(android.content.Context c, String destino) {
        String d = Formato.normalizar(destino);
        if (d.contains("cdmx") || d.contains("ciudad de mexico")) return R.drawable.dest_cdmx;
        if (d.contains("cabo san lucas")) return R.drawable.dest_los_cabos;
        if (d.contains("machu picchu")) return R.drawable.dest_cusco;
        int id = c.getResources().getIdentifier("dest_" + d.replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", ""),
                "drawable", c.getPackageName());
        return id != 0 ? id : R.drawable.dest_generico;
    }
}
