package logistica.dto;

public record LocalizacionDTO(
    double latitud,
    double longitud,
    double velocidad,
    Integer avance // opcional: si no llega, el camión conserva el que tenía
) {}
