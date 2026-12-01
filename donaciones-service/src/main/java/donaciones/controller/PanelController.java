package donaciones.controller;

import donaciones.domain.Bien;
import donaciones.domain.Donacion;
import donaciones.domain.EntidadBeneficiaria;
import donaciones.domain.EstadoDonacion;
import donaciones.domain.Necesidad;
import donaciones.domain.PersonaAdministradora;
import donaciones.domain.Subcategoria;
import donaciones.domain.donante.Persona;
import donaciones.domain.donante.PersonaHumana;
import donaciones.domain.donante.PersonaJuridica;
import donaciones.domain.donante.RepositorioPersonas;
import donaciones.grpc.LogisticaGrpcClient;
import donaciones.repository.DonacionRepository;
import donaciones.repository.EntidadBeneficiariaRepository;
import donaciones.repository.NotificacionRepository;
import donaciones.repository.PersonasAdministradorasRepository;
import donaciones.repository.SugerenciaAsignacionRepository;
import donaciones.web.SesionUsuario;
import io.grpc.StatusRuntimeException;
import io.javalin.http.Context;
import io.javalin.http.NotFoundResponse;
import logistica.grpc.DatosCamion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Mi panel: el resumen con el que arranca cada rol. Solo lee datos. */
public class PanelController {
  private static final Logger logger = LoggerFactory.getLogger(PanelController.class);
  // Cuántos elementos muestra cada lista del panel; el resto se ve en su pantalla
  private static final int MAXIMO_EN_LISTA = 5;
  private static final int MAXIMO_NOTIFICACIONES = 3;
  private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
  private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

  private final DonacionRepository donaciones;
  private final RepositorioPersonas personas;
  private final EntidadBeneficiariaRepository entidades;
  private final SugerenciaAsignacionRepository sugerencias;
  private final NotificacionRepository notificaciones;
  private final PersonasAdministradorasRepository administradoras;
  private final LogisticaGrpcClient logistica;

  public PanelController(DonacionRepository donaciones, RepositorioPersonas personas,
                         EntidadBeneficiariaRepository entidades, SugerenciaAsignacionRepository sugerencias,
                         NotificacionRepository notificaciones, PersonasAdministradorasRepository administradoras,
                         LogisticaGrpcClient logistica) {
    this.donaciones = donaciones;
    this.personas = personas;
    this.entidades = entidades;
    this.sugerencias = sugerencias;
    this.notificaciones = notificaciones;
    this.administradoras = administradoras;
    this.logistica = logistica;
  }

  public Map<String, Object> panelDonante(Context ctx) {
    Long usuarioId = ctx.sessionAttribute(SesionUsuario.USUARIO_ID);
    Persona persona = personas.buscarPorUsuario(usuarioId).orElseThrow(NotFoundResponse::new);
    List<Donacion> propias = donaciones.buscarPorUsuarioDonante(usuarioId);

    Map<String, Object> model = modeloBase("donante", persona.getNombre(), "Así vienen tus donaciones.");
    model.put("esJuridica", persona instanceof PersonaJuridica);
    model.put("indicadores", List.of(
        indicador("Donaciones registradas", propias.size(), "/donante/donaciones"),
        indicador("En preparación", contar(propias, EstadoDonacion.EN_DEPOSITO, EstadoDonacion.ASIGNADA,
            EstadoDonacion.LISTA_PARA_ENTREGAR), "/donante/donaciones"),
        indicador("En camino", contar(propias, EstadoDonacion.EN_TRASLADO), "/donante/seguimiento"),
        indicador("Entregadas", contar(propias, EstadoDonacion.ENTREGADA), "/donante/donaciones")));
    model.put("conProblemas", contar(propias, EstadoDonacion.ENTREGA_FALLIDA, EstadoDonacion.VENCIDA));
    model.put("donaciones", recientes(propias).stream()
        .map(d -> filaDonacion(d, nombreEntidad(d, "Sin entidad asignada"), "/donante/donaciones?historial=" + d.getId()))
        .toList());

    // Entidades que ya recibieron algo de esta persona, con cuántas donaciones
    model.put("entidadesAyudadas", propias.stream()
        .filter(d -> d.getEstado() == EstadoDonacion.ENTREGADA && d.getEntidadBeneficiaria() != null)
        .collect(Collectors.groupingBy(Donacion::getEntidadBeneficiaria, LinkedHashMap::new, Collectors.counting()))
        .entrySet().stream()
        .sorted(Map.Entry.<EntidadBeneficiaria, Long>comparingByValue().reversed())
        .limit(MAXIMO_EN_LISTA)
        .map(e -> Map.of("nombre", e.getKey().getRazonSocial(),
            "detalle", e.getValue() == 1 ? "1 donación entregada" : e.getValue() + " donaciones entregadas",
            "url", "/donante/entidades/" + e.getKey().getId()))
        .toList());

    // Necesidades sin cubrir de cualquier entidad: una por entidad, para mostrar variedad
    model.put("necesidades", entidades.obtenerTodas().stream()
        .flatMap(entidad -> necesidadesPendientes(entidad).stream().limit(1))
        .limit(MAXIMO_EN_LISTA - 1)
        .toList());

    cargarNotificaciones(model, "PERSONA", persona.getId());
    return model;
  }

  public Map<String, Object> panelEntidad(Context ctx) {
    Long usuarioId = ctx.sessionAttribute(SesionUsuario.USUARIO_ID);
    EntidadBeneficiaria entidad = entidades.buscarPorUsuario(usuarioId).orElseThrow(NotFoundResponse::new);
    List<Donacion> asignadas = donaciones.buscarPorUsuarioEntidad(usuarioId);
    List<Map<String, String>> pendientes = necesidadesPendientes(entidad);

    Map<String, Object> model = modeloBase("entidad", entidad.getRazonSocial(),
        "Lo que está por llegar y lo que todavía te hace falta.");
    model.put("indicadores", List.of(
        indicador("Necesidades sin cubrir", pendientes.size(), "/entidad/necesidades"),
        indicador("Por salir", contar(asignadas, EstadoDonacion.ASIGNADA, EstadoDonacion.LISTA_PARA_ENTREGAR),
            "/entidad/donaciones"),
        indicador("En camino", contar(asignadas, EstadoDonacion.EN_TRASLADO), "/entidad/seguimiento"),
        indicador("Recibidas", contar(asignadas, EstadoDonacion.ENTREGADA), "/entidad/donaciones")));
    model.put("sinUbicacion", !entidad.tieneUbicacion());
    model.put("enCamino", asignadas.stream()
        .filter(d -> d.getEstado() == EstadoDonacion.EN_TRASLADO)
        .map(d -> filaDonacion(d, "De " + d.getDonante().getNombre(), "/entidad/donaciones/" + d.getId() + "/recepcion"))
        .toList());
    model.put("donaciones", recientes(asignadas).stream()
        .map(d -> filaDonacion(d, "De " + d.getDonante().getNombre(), null))
        .toList());
    model.put("necesidades", pendientes.stream().limit(MAXIMO_EN_LISTA - 1).toList());
    cargarNotificaciones(model, "ENTIDAD", entidad.getId());
    return model;
  }

  public Map<String, Object> panelAdmin(Context ctx) {
    var administradora = administradoras.buscarPorUsuario(ctx.sessionAttribute(SesionUsuario.USUARIO_ID));
    List<Donacion> todas = donaciones.obtenerTodas();
    List<Persona> donantes = personas.obtenerTodas();
    List<EntidadBeneficiaria> beneficiarias = entidades.obtenerTodas();
    int asignacionesPendientes = sugerencias.obtenerTodas().size();

    Map<String, Object> model = modeloBase("admin",
        administradora.map(PersonaAdministradora::getNombre).orElse(""), "El estado general de DonaTrack.");
    model.put("indicadores", List.of(
        indicador("Donantes", donantes.size(), "/admin/donantes"),
        indicador("Entidades beneficiarias", beneficiarias.size(), "/admin/entidades"),
        indicador("En depósito", contar(todas, EstadoDonacion.EN_DEPOSITO), "/admin/donaciones"),
        indicador("Asignaciones pendientes", asignacionesPendientes, "/admin/asignaciones"),
        indicador("En camino", contar(todas, EstadoDonacion.EN_TRASLADO), "/admin/seguimiento"),
        indicador("Entregadas", contar(todas, EstadoDonacion.ENTREGADA), "/donaciones-entregadas")));
    model.put("estados", Arrays.stream(EstadoDonacion.values())
        .map(estado -> Map.of("clase", estado.name(), "texto", estado.nombre(), "cantidad", contar(todas, estado)))
        .toList());
    model.put("totalDonaciones", todas.size());
    model.put("personasHumanas", donantes.stream().filter(PersonaHumana.class::isInstance).count());
    model.put("personasJuridicas", donantes.stream().filter(PersonaJuridica.class::isInstance).count());

    List<Map<String, String>> pendientes = new ArrayList<>();
    agregarPendiente(pendientes, contar(todas, EstadoDonacion.ENTREGA_FALLIDA), "Entregas fallidas", "/admin/donaciones");
    agregarPendiente(pendientes, contar(todas, EstadoDonacion.VENCIDA), "Donaciones vencidas", "/admin/donaciones");
    agregarPendiente(pendientes, asignacionesPendientes, "Donaciones esperando que elijas entidad", "/admin/asignaciones");
    agregarPendiente(pendientes, beneficiarias.stream().filter(e -> !e.tieneUbicacion()).count(),
        "Entidades sin ubicación en los mapas", "/admin/entidades");
    model.put("pendientes", pendientes);

    model.put("donaciones", recientes(todas).stream()
        .map(d -> filaDonacion(d, d.getDonante().getNombre() + " → " + nombreEntidad(d, "sin asignar"), null))
        .toList());
    cargarFlota(model);
    administradora.ifPresentOrElse(
        a -> cargarNotificaciones(model, "ADMINISTRADORA", a.getId()),
        () -> model.put("notificaciones", List.of()));
    return model;
  }

  // Los camiones viven en Logística: si no responde, el resto del panel se muestra igual
  private void cargarFlota(Map<String, Object> model) {
    try {
      List<DatosCamion> camiones = logistica.obtenerCamiones();
      model.put("totalCamiones", camiones.size());
      model.put("flota", camiones.stream()
          .collect(Collectors.groupingBy(DatosCamion::getEstado, LinkedHashMap::new, Collectors.toList()))
          .entrySet().stream()
          .map(e -> Map.of("clase", e.getKey(), "texto", e.getValue().get(0).getEstadoTexto(),
              "cantidad", e.getValue().size()))
          .toList());
    } catch (StatusRuntimeException e) {
      logger.warn("No se pudo consultar la flota para el panel: {}", e.getStatus());
      model.put("errorFlota", "No se pudo consultar la flota en este momento.");
    }
  }

  private static Map<String, Object> modeloBase(String rol, String nombre, String subtitulo) {
    Map<String, Object> model = new HashMap<>();
    model.put("titulo", "Mi panel");
    model.put("rol", rol);
    model.put("seccion", "panel");
    model.put("nombre", Objects.toString(nombre, ""));
    model.put("subtitulo", subtitulo);
    return model;
  }

  // El número va como texto: en Handlebars un 0 cuenta como falso
  private static Map<String, String> indicador(String texto, long cantidad, String url) {
    return Map.of("texto", texto, "valor", Long.toString(cantidad), "url", url);
  }

  private static void agregarPendiente(List<Map<String, String>> pendientes, long cantidad, String texto, String url) {
    if (cantidad > 0) pendientes.add(Map.of("texto", texto, "valor", Long.toString(cantidad), "url", url));
  }

  private static long contar(List<Donacion> lista, EstadoDonacion... estados) {
    List<EstadoDonacion> buscados = List.of(estados);
    return lista.stream().filter(d -> buscados.contains(d.getEstado())).count();
  }

  private static List<Donacion> recientes(List<Donacion> lista) {
    return lista.stream()
        .sorted(Comparator.comparing(Donacion::getFecha).thenComparing(Donacion::getId).reversed())
        .limit(MAXIMO_EN_LISTA)
        .toList();
  }

  private static String nombreEntidad(Donacion donacion, String sinEntidad) {
    EntidadBeneficiaria entidad = donacion.getEntidadBeneficiaria();
    return entidad == null ? sinEntidad : entidad.getRazonSocial();
  }

  private static Map<String, Object> filaDonacion(Donacion donacion, String detalle, String url) {
    Bien bien = donacion.getBien();
    Map<String, Object> fila = new HashMap<>();
    fila.put("titulo", bien.getSubcategoria().nombre() + " · "
        + (bien.getCantidad() + " " + Objects.toString(bien.getUnidad(), "")).trim());
    fila.put("detalle", detalle + " · " + donacion.getFecha().format(FECHA));
    fila.put("estado", donacion.getEstado().name());
    fila.put("estadoTexto", donacion.getEstado().nombre());
    fila.put("url", url);
    return fila;
  }

  // Una fila por subcategoría que todavía no llegó a lo pedido, con las claves que usa necesidad.hbs
  private static List<Map<String, String>> necesidadesPendientes(EntidadBeneficiaria entidad) {
    List<Map<String, String>> filas = new ArrayList<>();
    for (Necesidad necesidad : entidad.getNecesidades()) {
      necesidad.getCantidadesRequeridas().entrySet().stream()
          .sorted(Map.Entry.comparingByKey())
          .forEach(pedido -> {
            Subcategoria subcategoria = pedido.getKey();
            int requerido = pedido.getValue();
            int suplido = necesidad.getCantidadesSuplidas().getOrDefault(subcategoria, 0);
            if (suplido >= requerido) return;
            filas.add(Map.of(
                "subcategoriaTexto", subcategoria.nombre(),
                "entidad", Objects.toString(entidad.getRazonSocial(), ""),
                "idEntidad", String.valueOf(entidad.getId()),
                "tipo", necesidad.isRenovacion() ? "Recurrente" : "Extraordinaria",
                "porcentaje", Long.toString(Math.round(100.0 * suplido / requerido)),
                "detalle", suplido + " de " + requerido + " " + subcategoria.unidad()));
          });
    }
    return filas;
  }

  private void cargarNotificaciones(Map<String, Object> model, String tipo, Long id) {
    model.put("notificaciones", notificaciones.buscarPorReceptor(tipo, id).stream()
        .limit(MAXIMO_NOTIFICACIONES)
        .map(n -> Map.of("fecha", n.getFecha().format(FECHA_HORA), "mensaje", n.getMensaje(), "leida", n.isLeida()))
        .toList());
  }
}
