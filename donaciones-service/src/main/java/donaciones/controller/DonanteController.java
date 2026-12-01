package donaciones.controller;

import donaciones.domain.notificacion.Contacto;
import donaciones.domain.donante.Persona;
import donaciones.domain.donante.PersonaHumana;
import donaciones.domain.donante.PersonaJuridica;
import donaciones.domain.donante.Genero;
import donaciones.domain.donante.RazonSocial;
import donaciones.domain.donante.TipoDoc;
import donaciones.domain.donante.Usuario;
import donaciones.domain.donante.Rol;
import donaciones.dto.ContactoResponseDTO;
import donaciones.dto.DonantePatchDTO;
import donaciones.dto.DonanteRequestDTO;
import donaciones.dto.DonanteResponseDTO;
import donaciones.dto.ContactoDTO;
import donaciones.domain.donante.RepositorioPersonas;
import donaciones.repository.UsuarioRepository;
import donaciones.domain.notificacion.ContactoPorEmail;
import donaciones.domain.notificacion.ContactoPorSMS;
import donaciones.domain.notificacion.ContactoPorWhatsApp;
import donaciones.domain.cargaCSV.ImportadorPersonas;
import donaciones.domain.cargaCSV.MapeoCsvEnPersonaException;
import donaciones.domain.cargaCSV.ResultadoImportacion;
import donaciones.web.CamposFormulario;
import donaciones.web.SesionUsuario;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.http.NotFoundResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class DonanteController {
  private static final Logger logger = LoggerFactory.getLogger(DonanteController.class);

  private final RepositorioPersonas personasRepository;
  private final Notificador notificador;

  public DonanteController(RepositorioPersonas personasRepository, Notificador notificador) {
    this.personasRepository = personasRepository;
    this.notificador = notificador;
  }

  public void listar(Context ctx) {
    try {
      List<DonanteResponseDTO> respuesta = personasRepository.obtenerTodas()
          .stream()
          .map(DonanteController::toResponseDTO)
          .toList();
      ctx.json(respuesta);
    } catch (RuntimeException e) {
      logger.error("Error al listar donantes", e);
      ctx.status(HttpStatus.INTERNAL_SERVER_ERROR).result("Error al listar donantes: " + e.getMessage());
    }
  }

  public void obtener(Context ctx) {
    try {
      Long id = Long.parseLong(ctx.pathParam("id"));
        Persona donante = personasRepository.buscarPorId(id)
          .orElseThrow(() -> new IllegalArgumentException("No se encontró un donante"));
        ctx.json(toResponseDTO(donante));
    } catch (IllegalArgumentException e) {
      logger.warn("Error al obtener donante: {}", e.getMessage());
      ctx.status(HttpStatus.NOT_FOUND).result(e.getMessage());
    } catch (RuntimeException e) {
      logger.error("Error inesperado al obtener donante", e);
      ctx.status(HttpStatus.INTERNAL_SERVER_ERROR).result("Error al obtener donante: " + e.getMessage());
    }
  }

  public void crear(Context ctx) {
    try {
      DonanteRequestDTO dto = ctx.bodyAsClass(DonanteRequestDTO.class);
      personasRepository.agregar(crearPersona(dto));
      ctx.status(HttpStatus.CREATED).result("Donante registrado");
    } catch (IllegalArgumentException e) {
      logger.warn("Error de validacion al crear donante: {}", e.getMessage());
      ctx.status(HttpStatus.BAD_REQUEST).result(e.getMessage());
    } catch (RuntimeException e) {
      logger.error("Error inesperado al crear donante", e);
      ctx.status(HttpStatus.INTERNAL_SERVER_ERROR).result("Error al crear donante: " + e.getMessage());
    }
  }

  public void actualizar(Context ctx) {
    try {
      Long id = Long.parseLong(ctx.pathParam("id"));
      DonanteRequestDTO dto = ctx.bodyAsClass(DonanteRequestDTO.class);
      Persona nuevosDatos = crearPersona(dto);
      Persona existente = personasRepository.buscarPorIdParaActualizar(id)
          .orElseThrow(() -> new IllegalArgumentException("No se encontró un donante"));
      existente.actualizarseDesde(nuevosDatos);
      personasRepository.agregar(existente);
      ctx.result("Datos del donante actualizados");
    } catch (IllegalArgumentException e) {
      logger.warn("Error al actualizar donante: {}", e.getMessage());
      ctx.status(HttpStatus.NOT_FOUND).result(e.getMessage());
    } catch (RuntimeException e) {
      logger.error("Error inesperado al actualizar donante", e);
      ctx.status(HttpStatus.INTERNAL_SERVER_ERROR).result("Error al actualizar donante: " + e.getMessage());
    }
  }

  public void actualizarParcial(Context ctx) {
    try {
      Long id = Long.parseLong(ctx.pathParam("id"));
      DonantePatchDTO dto = ctx.bodyAsClass(DonantePatchDTO.class);
      List<Contacto> contactos = dto.contactos() == null ? null : crearContactos(dto.contactos());
      Persona existente = personasRepository.buscarPorIdParaActualizar(id)
          .orElseThrow(() -> new IllegalArgumentException("No se encontró un donante"));
      existente.actualizarDatosParciales(
          dto.nombre(), dto.documento(), dto.apellido(), dto.edad(), dto.direccion(), dto.rubro(), contactos);
      personasRepository.agregar(existente);
      ctx.result("Datos del donante actualizados parcialmente");
    } catch (IllegalArgumentException e) {
      logger.warn("Error al actualizar parcialmente donante: {}", e.getMessage());
      ctx.status(HttpStatus.NOT_FOUND).result(e.getMessage());
    } catch (RuntimeException e) {
      logger.error("Error inesperado al actualizar parcialmente donante", e);
      ctx.status(HttpStatus.INTERNAL_SERVER_ERROR).result("Error al actualizar donante: " + e.getMessage());
    }
  }

  public void eliminar(Context ctx) {
    try {
      Long id = Long.parseLong(ctx.pathParam("id"));
      personasRepository.eliminarPorId(id);
      ctx.result("Donante eliminado");
    } catch (RuntimeException e) {
      logger.error("Error al eliminar donante", e);
      ctx.status(HttpStatus.INTERNAL_SERVER_ERROR).result("Error al eliminar donante: " + e.getMessage());
    }
  }

  /** Traduce el contrato HTTP a objetos del dominio; no es una regla de negocio. */
  private Persona crearPersona(DonanteRequestDTO dto) {
    List<Contacto> contactos = crearContactos(dto.contactos());
    Contacto medioPredeterminado = contactos.get(0);

    return switch (dto.tipo().toUpperCase()) {
      case "HUMANA" -> new PersonaHumana(
          dto.nombre(), dto.apellido(), dto.edad(), null, dto.documento(), null,
          dto.direccion(), contactos, medioPredeterminado, null);
      case "JURIDICA" -> new PersonaJuridica(
          null, dto.documento(), dto.nombre(), null, dto.rubro(), new ArrayList<>(),
          contactos, medioPredeterminado, null);
      default -> throw new IllegalArgumentException("Tipo no compatible");
    };
  }

  private List<Contacto> crearContactos(List<ContactoDTO> contactosDto) {
    if (contactosDto == null || contactosDto.isEmpty()) {
      throw new IllegalArgumentException("La lista de contactos no puede ser nula o vacía");
    }
    return contactosDto.stream().map(this::crearContacto).toList();
  }

  private Contacto crearContacto(ContactoDTO dto) {
    return switch (dto.estrategia().toUpperCase()) {
      case "EMAIL" -> new ContactoPorEmail(dto.valor());
      case "WHATSAPP" -> new ContactoPorWhatsApp(dto.valor());
      case "SMS" -> new ContactoPorSMS(dto.valor());
      default -> throw new IllegalArgumentException("Estrategia de notificacion invalida: " + dto.estrategia());
    };
  }

  private static DonanteResponseDTO toResponseDTO(Persona persona) {
    if (persona instanceof PersonaHumana humana) {
      return new DonanteResponseDTO(
          "HUMANA",
          humana.getDocumento(),
          humana.getNombre(),
          humana.getApellido(),
          humana.getEdad(),
          humana.getDireccion(),
          null,
          null,
          toContactosDTO(humana.getContactos())
      );
    }

    if (persona instanceof PersonaJuridica juridica) {
      return new DonanteResponseDTO(
          "JURIDICA",
          juridica.getDocumento(),
          juridica.getNombre(),
          null,
          null,
          null,
          juridica.getRazonSocial() == null ? null : juridica.getRazonSocial().name(),
          juridica.getRubro(),
          toContactosDTO(juridica.getContactos())
      );
    }

    return new DonanteResponseDTO(
        "DESCONOCIDA",
        persona.getDocumento(),
        persona.getNombre(),
        null,
        null,
        null,
        null,
        null,
        toContactosDTO(persona.getContactos())
    );
  }

  private static List<ContactoResponseDTO> toContactosDTO(List<Contacto> contactos) {
    return contactos.stream()
        .map(contacto -> new ContactoResponseDTO(contacto.getEstrategia(), contacto.getValor()))
        .toList();
  }

  public Map<String, Object> donantes(Context ctx) {
    String busqueda = Objects.requireNonNullElse(ctx.queryParam("q"), "").trim();
    String tipo = Objects.requireNonNullElse(ctx.queryParam("tipo"), "").trim().toUpperCase(Locale.ROOT);
    boolean tipoInvalido = !tipo.isEmpty() && !tipo.equals("HUMANA") && !tipo.equals("JURIDICA");

    Map<String, Object> model = new HashMap<>();
    model.put("titulo", "Donantes registrados");
    model.put("rol", "admin");
    model.put("seccion", "donantes");
    model.put("busqueda", busqueda);
    model.put("tipoElegido", tipo);

    model.put("donantes", tipoInvalido ? List.of() : personasRepository.obtenerTodas().stream()
        .filter(p -> tipo.isEmpty()
            || ("HUMANA".equals(tipo) && p instanceof PersonaHumana)
            || ("JURIDICA".equals(tipo) && p instanceof PersonaJuridica))
        .filter(p -> coincideBusqueda(p, busqueda))
        .map(DonanteController::donanteParaTabla)
        .toList());
    return model;
  }

  public Map<String, Object> donante(Context ctx) {
    Long id;
    try {
      id = Long.valueOf(ctx.pathParam("id"));
    } catch (NumberFormatException e) {
      throw new NotFoundResponse();
    }

    Persona persona = personasRepository.buscarPorId(id).orElseThrow(NotFoundResponse::new);
    Map<String, Object> detalle = donanteParaDetalle(persona);

    Map<String, Object> model = new HashMap<>();
    model.put("titulo", detalle.get("nombreCompleto"));
    model.put("rol", "admin");
    model.put("seccion", "donantes");
    model.put("donante", detalle);
    return model;
  }

  public Map<String, Object> misDatos(Context ctx) {
    Persona persona = personaDeLaSesion(ctx);
    Map<String, Object> model = modeloMisDatos(ctx, persona);
    if (persona instanceof PersonaHumana humana) {
      // Como texto, porque una edad 0 en Handlebars cuenta como falsa
      model.put("edad", Objects.toString(humana.getEdad(), ""));
      model.put("genero", humana.getGenero() == null ? "" : humana.getGenero().name());
      model.put("direccion", humana.getDireccion());
    } else if (persona instanceof PersonaJuridica juridica) {
      model.put("rubro", juridica.getRubro());
    }
    model.put("telefono", primerValor(persona, ContactoPorSMS.class));
    Contacto preferido = persona.getMedioPredeterminado();
    model.put("medio", preferido instanceof ContactoPorSMS ? "SMS"
        : preferido instanceof ContactoPorWhatsApp ? "WHATSAPP" : "EMAIL");
    return model;
  }

  public void actualizarMisDatos(Context ctx) {
    Persona persona = personaDeLaSesion(ctx);
    try {
      guardarMisDatos(ctx, persona);
    } catch (IllegalArgumentException e) {
      Map<String, Object> model = modeloMisDatos(ctx, persona);
      // Se conserva lo que se había escrito
      for (String campo : List.of("edad", "genero", "direccion", "rubro", "telefono", "medio")) {
        model.put(campo, Objects.requireNonNullElse(ctx.formParam(campo), ""));
      }
      model.put("error", e.getMessage());
      ctx.status(HttpStatus.BAD_REQUEST).render("donante/mis-datos", model);
      return;
    }
    ctx.sessionAttribute("aviso", "Datos actualizados.");
    ctx.redirect("/donante/mis-datos", HttpStatus.SEE_OTHER);
  }

  // Primero se valida todo, así un error no deja la persona modificada a medias.
  // Nombre, apellido, tipo, documento y correo de la cuenta no se leen del formulario: no se pueden cambiar
  private void guardarMisDatos(Context ctx, Persona persona) {
    String telefono = CamposFormulario.campo(ctx, "telefono");
    String medio = CamposFormulario.campo(ctx, "medio");
    Class<? extends Contacto> tipoPreferido = switch (medio) {
      case "EMAIL" -> ContactoPorEmail.class;
      case "SMS" -> ContactoPorSMS.class;
      case "WHATSAPP" -> ContactoPorWhatsApp.class;
      default -> throw new IllegalArgumentException("Elegí un medio de contacto válido.");
    };
    if (medio.equals("SMS") && telefono.isEmpty()) {
      throw new IllegalArgumentException("Completá el teléfono del medio de contacto elegido.");
    }
    // El teléfono es el único contacto que se edita: el de los otros medios tiene que existir
    if (!medio.equals("SMS") && persona.getContactos().stream().noneMatch(tipoPreferido::isInstance)) {
      throw new IllegalArgumentException("Elegí un medio de contacto válido.");
    }

    if (persona instanceof PersonaHumana humana) {
      Integer edad = leerEdad(ctx);
      String textoGenero = CamposFormulario.campo(ctx, "genero");
      Genero genero = humana.getGenero();
      if (!textoGenero.isEmpty()) {
        try {
          genero = Genero.valueOf(textoGenero);
        } catch (IllegalArgumentException e) {
          throw new IllegalArgumentException("Elegí un género válido.");
        }
      }
      humana.actualizarPerfil(edad, genero, CamposFormulario.campo(ctx, "direccion"));
    } else if (persona instanceof PersonaJuridica juridica) {
      juridica.actualizarRubro(CamposFormulario.campo(ctx, "rubro"));
    }

    persona.actualizarTelefonoSms(telefono);
    // Si el preferido ya era de ese medio, se mantiene (puede haber más de uno)
    if (!tipoPreferido.isInstance(persona.getMedioPredeterminado())) {
      persona.setMedioPredeterminado(persona.getContactos().stream()
          .filter(tipoPreferido::isInstance)
          .findFirst()
          .orElseThrow());
    }
  }

  private static Integer leerEdad(Context ctx) {
    String texto = CamposFormulario.campo(ctx, "edad");
    if (texto.isEmpty()) return null;
    int edad;
    try {
      edad = Integer.parseInt(texto);
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("La edad debe ser un número entero.");
    }
    if (edad < 0 || edad > 100) throw new IllegalArgumentException("La edad debe estar entre 0 y 100.");
    return edad;
  }

  // Lo que la pantalla muestra siempre, incluidos los datos que no se editan
  private Map<String, Object> modeloMisDatos(Context ctx, Persona persona) {
    Map<String, Object> model = new HashMap<>();
    model.put("titulo", "Mis datos");
    model.put("rol", "donante");
    model.put("seccion", "mis-datos");
    model.put("nombre", persona.getNombre());
    model.put("tipoDoc", persona.getTipoDoc() == null ? "Documento" : persona.getTipoDoc().name());
    model.put("documento", persona.getDocumento());
    model.put("email", SesionUsuario.actual(ctx).getNombreUsuario());
    model.put("whatsapp", primerValor(persona, ContactoPorWhatsApp.class));
    if (persona instanceof PersonaHumana humana) {
      model.put("esHumana", true);
      model.put("apellido", humana.getApellido());
      model.put("sinGenero", humana.getGenero() == null);
    } else if (persona instanceof PersonaJuridica juridica) {
      model.put("esHumana", false);
      model.put("tipoJuridica", razonSocialTexto(juridica.getRazonSocial()));
    }
    return model;
  }

  private static String primerValor(Persona persona, Class<? extends Contacto> tipo) {
    return persona.getContactos().stream()
        .filter(tipo::isInstance)
        .map(Contacto::getValor)
        .findFirst()
        .orElse("");
  }

  private Persona personaDeLaSesion(Context ctx) {
    return personasRepository.buscarPorUsuario(ctx.sessionAttribute(SesionUsuario.USUARIO_ID))
        .orElseThrow(NotFoundResponse::new);
  }

  private static boolean coincideBusqueda(Persona persona, String busqueda) {
    if (busqueda.isEmpty()) return true;
    String texto = busqueda.toLowerCase(Locale.ROOT);
    String textoSinPuntos = texto.replace(".", "");
    if (nombreCompleto(persona).toLowerCase(Locale.ROOT).contains(texto)) return true;
    String documento = Objects.toString(persona.getDocumento(), "").toLowerCase(Locale.ROOT);
    if (!documento.isEmpty() && (documento.contains(texto) || documento.replace(".", "").contains(textoSinPuntos))) {
      return true;
    }
    return persona.getContactos() != null && persona.getContactos().stream()
        .anyMatch(c -> Objects.toString(c.getValor(), "").toLowerCase(Locale.ROOT).contains(texto));
  }

  private static Map<String, Object> donanteParaTabla(Persona persona) {
    return Map.of(
        "id", persona.getId().toString(),
        "nombreCompleto", nombreCompleto(persona),
        "tipoTexto", persona instanceof PersonaJuridica ? "Persona jurídica" : "Persona humana",
        "documentoTexto", documentoTexto(persona),
        "email", primerContacto(persona, ContactoPorEmail.class),
        "telefono", primerTelefono(persona));
  }

  private static Map<String, Object> donanteParaDetalle(Persona persona) {
    Map<String, Object> detalle = new HashMap<>();
    detalle.put("id", persona.getId().toString());
    detalle.put("nombreCompleto", nombreCompleto(persona));
    detalle.put("documentoTexto", documentoTexto(persona));
    detalle.put("usuario", persona.getUsuario() != null ? persona.getUsuario().getNombreUsuario() : "Sin usuario asignado");

    if (persona instanceof PersonaHumana humana) {
      detalle.put("esHumana", true);
      detalle.put("tipoTexto", "Persona humana");
      detalle.put("subtipo", "");
      detalle.put("edad", humana.getEdad() != null ? humana.getEdad() + " años" : "—");
      detalle.put("genero", generoTexto(humana.getGenero()));
      detalle.put("direccion", textoNoVacio(humana.getDireccion()));
    } else if (persona instanceof PersonaJuridica juridica) {
      detalle.put("esHumana", false);
      detalle.put("tipoTexto", "Persona jurídica");
      detalle.put("subtipo", razonSocialTexto(juridica.getRazonSocial()));
      detalle.put("rubro", textoNoVacio(juridica.getRubro()));
      List<String> representantes = juridica.getRepresentantesHabilitados() == null ? List.of()
          : juridica.getRepresentantesHabilitados().stream()
              .map(r -> nombreCompleto(r) + (r.getDocumento() != null && !r.getDocumento().isBlank() ? " · " + r.getDocumento() : ""))
              .toList();
      detalle.put("representantes", representantes);
    } else {
      detalle.put("esHumana", false);
      detalle.put("tipoTexto", "Donante");
      detalle.put("subtipo", "");
      detalle.put("rubro", "—");
    }

    Contacto predeterminado = persona.getMedioPredeterminado();
    List<Map<String, Object>> contactos = persona.getContactos() == null ? List.of()
        : persona.getContactos().stream()
            .map(c -> Map.<String, Object>of(
                "medio", medioTexto(c),
                "valor", Objects.toString(c.getValor(), "—"),
                "predeterminado", predeterminado != null && c.equals(predeterminado)))
            .toList();
    detalle.put("contactos", contactos);
    return detalle;
  }

  private static String nombreCompleto(Persona persona) {
    String nombre = Objects.toString(persona.getNombre(), "").trim();
    if (persona instanceof PersonaHumana humana) {
      String apellido = Objects.toString(humana.getApellido(), "").trim();
      String completo = (nombre + " " + apellido).trim();
      return completo.isEmpty() ? "—" : completo;
    }
    return nombre.isEmpty() ? "—" : nombre;
  }

  private static String documentoTexto(Persona persona) {
    String doc = Objects.toString(persona.getDocumento(), "").trim();
    if (doc.isEmpty()) return "—";
    return persona.getTipoDoc() != null ? persona.getTipoDoc().name() + " " + doc : doc;
  }

  private static String primerContacto(Persona persona, Class<? extends Contacto> tipo) {
    if (persona.getContactos() == null) return "—";
    return persona.getContactos().stream()
        .filter(tipo::isInstance)
        .map(Contacto::getValor)
        .filter(v -> v != null && !v.isBlank())
        .findFirst()
        .orElse("—");
  }

  private static String primerTelefono(Persona persona) {
    if (persona.getContactos() == null) return "—";
    return persona.getContactos().stream()
        .filter(c -> c instanceof ContactoPorSMS || c instanceof ContactoPorWhatsApp)
        .map(Contacto::getValor)
        .filter(v -> v != null && !v.isBlank())
        .findFirst()
        .orElse("—");
  }

  private static String medioTexto(Contacto contacto) {
    if (contacto instanceof ContactoPorEmail) return "Email";
    if (contacto instanceof ContactoPorSMS) return "SMS";
    if (contacto instanceof ContactoPorWhatsApp) return "WhatsApp";
    return contacto.getEstrategia();
  }

  private static String generoTexto(Genero genero) {
    if (genero == null) return "—";
    return switch (genero) {
      case MASCULINO -> "Masculino";
      case FEMENINO -> "Femenino";
      case NO_BINARIO -> "No binario";
    };
  }

  private static String razonSocialTexto(RazonSocial razonSocial) {
    if (razonSocial == null) return "";
    return switch (razonSocial) {
      case GUBERNAMENTAL -> "Gubernamental";
      case ONG -> "ONG";
      case EMPRESA -> "Empresa";
      case INSTITUCION -> "Institución";
    };
  }

  private static String textoNoVacio(String valor) {
    return valor == null || valor.isBlank() ? "—" : valor;
  }

  public Map<String, Object> donanteNuevo(Context ctx) {
    Map<String, Object> model = new HashMap<>();
    model.put("titulo", "Registrar donante");
    model.put("rol", "admin");
    model.put("seccion", "donante-nuevo");
    // La pestaña viaja en la URL: /admin/donantes/nuevo?tipo=HUMANA|JURIDICA
    model.put("tipo", Objects.requireNonNullElse(ctx.queryParam("tipo"), "HUMANA"));
    return model;
  }

  public void registrarDonante(Context ctx) {
    // Como en el registro público: un correo ya usado vuelve al form con el aviso, en vez de un 500
    if (new UsuarioRepository().buscarPorNombreUsuario(ctx.formParam("email")).isPresent()) {
      Map<String, Object> model = this.donanteNuevo(ctx);
      for (String campo : List.of("tipo", "nombre", "apellido", "edad", "tipoDoc", "documento", "genero", "direccion",
          "razonSocial", "tipoJuridica", "rubro", "email", "telefono", "medio")) {
        model.put(campo, Objects.requireNonNullElse(ctx.formParam(campo), ""));
      }
      model.put("error", "Ya existe un donante con ese correo electrónico.");
      ctx.status(HttpStatus.CONFLICT).render("admin/donante-nuevo", model);
      return;
    }
    List<Contacto> contactos = new ArrayList<>();
    contactos.add(new ContactoPorEmail(ctx.formParam("email")));
    if (!ctx.formParam("telefono").isBlank()) {
      contactos.add(new ContactoPorSMS(ctx.formParam("telefono")));
    }
    Contacto medioPredeterminado = contactos.stream()
        .filter(contacto -> contacto.getEstrategia().contains(ctx.formParam("medio")))
        .findFirst()
        .orElse(contactos.get(0));
    String passwordProvisoria = "password_provisoria";
    Usuario usuario = new Usuario(ctx.formParam("email"), passwordProvisoria, Rol.DONANTE);

    Persona donante = "HUMANA".equals(ctx.formParam("tipo"))
        ? new PersonaHumana(ctx.formParam("nombre"), ctx.formParam("apellido"),
            ctx.formParamAsClass("edad", Integer.class).allowNullable().get(),
            TipoDoc.valueOf(ctx.formParam("tipoDoc")), ctx.formParam("documento"),
            Genero.valueOf(ctx.formParam("genero")), ctx.formParam("direccion"),
            contactos, medioPredeterminado, usuario)
        : new PersonaJuridica(TipoDoc.CUIT, ctx.formParam("documento"), ctx.formParam("razonSocial"),
            RazonSocial.valueOf(ctx.formParam("tipoJuridica")), ctx.formParam("rubro"), new ArrayList<>(),
            contactos, medioPredeterminado, usuario);
    personasRepository.agregar(donante);
    notificador.bienvenida(donante, passwordProvisoria);
    ctx.sessionAttribute("aviso", "Donante registrado. Le enviamos el mail de bienvenida.");

    // "Registrar y cargar donación" manda siguiente=donacion para seguir directo con la donación
    if ("donacion".equals(ctx.formParam("siguiente"))) {
      ctx.redirect("/admin/donaciones/nueva");
    } else {
      ctx.redirect("/admin/donantes/nuevo");
    }
  }

  public Map<String, Object> importacion(Context ctx) {
    Map<String, Object> model = new HashMap<>();
    model.put("titulo", "Importar donantes");
    model.put("rol", "admin");
    model.put("seccion", "importacion");
    // Después de importar, el POST deja el resultado en la sesión y se muestra una sola vez
    model.put("resultado", ctx.consumeSessionAttribute("resultadoImportacion"));
    return model;
  }

  public void importar(Context ctx) {
    try {
      ResultadoImportacion resultado = new ImportadorPersonas(personasRepository)
          .importarPersonasDesdeCSV(ctx.uploadedFile("archivo").content());
      ctx.sessionAttribute("resultadoImportacion", resultado);
      ctx.sessionAttribute("aviso", "Importación terminada.");
      ctx.redirect("/admin/importacion", HttpStatus.SEE_OTHER);
    } catch (MapeoCsvEnPersonaException e) {
      Map<String, Object> model = importacion(ctx);
      model.put("error", "El archivo no tiene el formato esperado. No se importó ningún donante.");
      ctx.status(400).render("admin/importacion", model);
    }
  }
}
