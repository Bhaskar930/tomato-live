package com.tomato.live.common;

public final class GeoUtils {

    private static final double EARTH_RADIUS_KM = 6371.0;
    private static final double ROAD_FACTOR = 1.35;
    private static final double AVG_SPEED_KMH = 25.0;

    private GeoUtils() {
    }

    public static double haversineKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double rLat1 = Math.toRadians(lat1);
        double rLat2 = Math.toRadians(lat2);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(rLat1) * Math.cos(rLat2)
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }

    public static long estimateEtaSeconds(double distanceKm, int pickupBufferSeconds) {
        double roadKm = Math.max(0.0, distanceKm) * ROAD_FACTOR;
        double hours = roadKm / AVG_SPEED_KMH;
        return Math.round(hours * 3600.0) + Math.max(0, pickupBufferSeconds);
    }
}
