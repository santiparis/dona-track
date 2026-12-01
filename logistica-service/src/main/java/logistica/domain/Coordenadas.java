package logistica.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import javax.persistence.Embeddable;


@Embeddable
public class Coordenadas {

  // De acá salen todas las rutas
  public static final Coordenadas DEPOSITO = new Coordenadas(-34.598, -58.420);

  private double latitud;
  private double longitud;

// los jsonProperty los usara jackson para crear los objetos de json a dominio
  @JsonCreator
  public Coordenadas(@JsonProperty("latitud") double latitud, @JsonProperty("longitud") double longitud) {
    if (latitud < -90 || latitud > 90) {
      throw new IllegalArgumentException("Latitud inválida");
    }

    if (longitud < -180 || longitud > 180) {
      throw new IllegalArgumentException("Longitud inválida");
    }

    this.latitud = latitud;
    this.longitud = longitud;
  }


  protected Coordenadas() {
  }

  public double getLatitud() {
    return latitud;
  }

  public double getLongitud() {
    return longitud;
  }
}