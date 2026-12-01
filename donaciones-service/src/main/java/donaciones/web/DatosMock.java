package donaciones.web;

import donaciones.domain.Donacion;
import donaciones.domain.EntidadBeneficiaria;
import donaciones.domain.RegistroCambioEstado;
import donaciones.domain.Subcategoria;

import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DatosMock {

  // Las entregas reales, de la más nueva a la más vieja, con lo que la base todavía no tiene:
  // foto, una URL como Bien.foto (las del mock son fotos libres de Wikimedia Commons, una por subcategoría)
  public static List<Map<String, Object>> donacionesEntregadas(List<Donacion> entregadas) {
    String commons = "https://thumb.wikimedia.org/wikipedia/commons/thumb/";
    Map<Subcategoria, String> fotos = Map.of(
        Subcategoria.BANCOS, commons + "e/e9/Classroom_-_Basic_Desks_-_Loxton_Historical_Village_%282020-10-22_09.30.20_by_Michael_Coghlan%29.jpg/960px-Classroom_-_Basic_Desks_-_Loxton_Historical_Village_%282020-10-22_09.30.20_by_Michael_Coghlan%29.jpg",
        Subcategoria.SILLAS, "https://upload.wikimedia.org/wikipedia/commons/5/51/Wooden_Chair.jpg",
        Subcategoria.FIDEOS, commons + "2/26/Pasta_products_from_the_Albert_Heijn%2C_Winschoten_%282018%29.jpg/960px-Pasta_products_from_the_Albert_Heijn%2C_Winschoten_%282018%29.jpg",
        Subcategoria.LECHE, commons + "2/2d/Cartons_of_Nature%27s_Promise_milk_%2850855058622%29.jpg/960px-Cartons_of_Nature%27s_Promise_milk_%2850855058622%29.jpg",
        Subcategoria.CAMPERAS, commons + "e/e9/Blazer_Jackets_on_Rack_%28Unsplash%29.jpg/960px-Blazer_Jackets_on_Rack_%28Unsplash%29.jpg");
    return entregadas.stream()
        .sorted(Comparator.comparing(Donacion::getId).reversed())
        .map(donacion -> {
          EntidadBeneficiaria entidad = donacion.getEntidadBeneficiaria();
          List<RegistroCambioEstado> historial = donacion.getHistorialEstados();
          Map<String, Object> entrega = new HashMap<>();
          entrega.put("entidad", entidad.getRazonSocial());
          entrega.put("bien", donacion.getBien().getSubcategoria().nombre());
          entrega.put("cantidad", donacion.getBien().getCantidad() + " " + donacion.getBien().getUnidad());
          entrega.put("fecha", historial.get(historial.size() - 1).fecha().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
          entrega.put("foto", fotos.getOrDefault(donacion.getBien().getSubcategoria(), ""));
          // Flag aparte porque una coordenada 0 en Handlebars cuenta como falsa
          entrega.put("tieneUbicacion", entidad.tieneUbicacion());
          if (entidad.tieneUbicacion()) {
            entrega.put("latitud", entidad.getLatitud());
            entrega.put("longitud", entidad.getLongitud());
          }
          return entrega;
        })
        .toList();
  }
}
