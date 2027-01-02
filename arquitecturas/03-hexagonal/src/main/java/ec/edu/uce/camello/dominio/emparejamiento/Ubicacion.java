package ec.edu.uce.camello.dominio.emparejamiento;

public record Ubicacion(double latitud, double longitud) {

    private static final double RADIO_DE_LA_TIERRA_EN_KM = 6371;
    private static final double KM_PARA_ESTAR_CERCA = 2;

    public boolean estaCercaDe(Ubicacion otra) {
        return kmHasta(otra) <= KM_PARA_ESTAR_CERCA;
    }

    /** Distancia en línea recta con la fórmula del haversine. */
    public double kmHasta(Ubicacion otra) {
        double latitudes = Math.toRadians(otra.latitud - latitud);
        double longitudes = Math.toRadians(otra.longitud - longitud);
        double a = Math.pow(Math.sin(latitudes / 2), 2)
                + Math.cos(Math.toRadians(latitud)) * Math.cos(Math.toRadians(otra.latitud))
                * Math.pow(Math.sin(longitudes / 2), 2);
        return 2 * RADIO_DE_LA_TIERRA_EN_KM * Math.asin(Math.sqrt(a));
    }
}
