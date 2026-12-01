package donaciones.web;

import io.javalin.http.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Lectura y validación de campos de formulario. Los errores salen como IllegalArgumentException. */
public final class CamposFormulario {

  private CamposFormulario() { }

  public static String campo(Context ctx, String nombre) {
    String valor = Objects.requireNonNullElse(ctx.formParam(nombre), "").trim();
    if (valor.length() > 255) throw new IllegalArgumentException("Los campos deben tener hasta 255 caracteres.");
    return valor;
  }

  public static String obligatorio(Context ctx, String nombre, String etiqueta) {
    String valor = campo(ctx, nombre);
    if (valor.isEmpty()) throw new IllegalArgumentException(etiqueta + " es obligatorio.");
    return valor;
  }

  public static String validarEmail(String email, String mensajeError) {
    if (email.length() > 254 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
      throw new IllegalArgumentException(mensajeError);
    }
    return email.toLowerCase(Locale.ROOT);
  }

  public static double coordenada(Context ctx, String nombre, String etiqueta) {
    String valor = obligatorio(ctx, nombre, etiqueta);
    try {
      // Se acepta la coma decimal
      return Double.parseDouble(valor.replace(',', '.'));
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException(etiqueta + " debe ser un número, por ejemplo -34.6037.");
    }
  }

  /** Correos de representantes de una entidad: opcionales, separados por comas, punto y coma o saltos de línea. */
  public static List<String> correosRepresentantes(Context ctx) {
    List<String> correos = new ArrayList<>();
    String texto = Objects.requireNonNullElse(ctx.formParam("correos"), "");
    if (texto.length() > 5000) throw new IllegalArgumentException("La lista de correos es demasiado larga.");
    for (String correo : texto.split("\\R|[,;]")) {
      if (!correo.isBlank()) {
        correos.add(validarEmail(correo.trim(), "Revisá los correos de representantes. La dirección «" + correo.trim() + "» no es válida."));
      }
    }
    return correos;
  }
}
