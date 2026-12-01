import donaciones.controller.EntidadesBeneficiariasController;
import donaciones.domain.EntidadBeneficiaria;
import donaciones.domain.Necesidad;
import donaciones.domain.Periodo;
import donaciones.domain.Subcategoria;
import donaciones.dto.EntidadBeneficiariaDTO;
import donaciones.dto.EntidadBeneficiariaPatchDTO;
import donaciones.dto.NecesidadDTO;
import donaciones.repository.EntidadBeneficiariaRepository;
import donaciones.web.templates.JavalinHandlebars;
import io.github.flbulgarelli.jpa.extras.test.SimplePersistenceTest;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.http.NotFoundResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EntidadesBeneficiariasControllerTest implements SimplePersistenceTest {

    private EntidadBeneficiariaRepository entidadesRepository;
    private EntidadesBeneficiariasController controller;
    private Context ctx;

    @BeforeEach
    void setUp() {
        entidadesRepository = new EntidadBeneficiariaRepository();
        controller = new EntidadesBeneficiariasController(entidadesRepository);
        ctx = mock(Context.class, RETURNS_DEEP_STUBS);
    }

    @Test
    void postCreaLaEntidadBeneficiaria() {
        when(ctx.bodyAsClass(EntidadBeneficiariaDTO.class)).thenReturn(new EntidadBeneficiariaDTO(
                "Escuela rural N°10", "Ruta 5 km 120", -34.4705, -59.489, "1144445555", List.of("direccion@escuela10.edu.ar")));

        controller.postEntidadBeneficiaria(ctx);

        assertEquals(1, entidadesRepository.obtenerTodas().size());
        assertEquals("Escuela rural N°10", entidadesRepository.obtenerTodas().get(0).getRazonSocial());
        verify(ctx).status(HttpStatus.CREATED);
    }

    @Test
    void putActualizaLosDatosDeLaEntidad() {
        EntidadBeneficiaria entidad = guardarEscuela();
        when(ctx.pathParam("id")).thenReturn(entidad.getId().toString());
        when(ctx.bodyAsClass(EntidadBeneficiariaDTO.class)).thenReturn(new EntidadBeneficiariaDTO(
                "Escuela rural N°10", "Ruta 5 km 130", -34.4705, -59.489, "1166667777", List.of("direccion@escuela10.edu.ar")));

        controller.putEntidadBeneficiaria(ctx);

        assertEquals("Ruta 5 km 130", entidad.getDireccion());
        assertEquals("1166667777", entidad.getTelefono());
    }

    @Test
    void patchCambiaSoloLosDatosQueLlegan() {
        EntidadBeneficiaria entidad = guardarEscuela();
        when(ctx.pathParam("id")).thenReturn(entidad.getId().toString());
        when(ctx.bodyAsClass(EntidadBeneficiariaPatchDTO.class))
                .thenReturn(new EntidadBeneficiariaPatchDTO(null, null, null, null, "1166667777", null));

        controller.patchEntidadBeneficiaria(ctx);

        assertEquals("1166667777", entidad.getTelefono());
        assertEquals("Ruta 5 km 120", entidad.getDireccion());
    }

    @Test
    void putDeUnaEntidadInexistenteDevuelveNotFound() {
        when(ctx.pathParam("id")).thenReturn("404");
        when(ctx.bodyAsClass(EntidadBeneficiariaDTO.class)).thenReturn(new EntidadBeneficiariaDTO(
                "Escuela rural N°10", "Ruta 5 km 130", -34.4705, -59.489, "1166667777", List.of()));

        controller.putEntidadBeneficiaria(ctx);

        verify(ctx).status(HttpStatus.NOT_FOUND);
    }

    @Test
    void deleteEliminaLaEntidad() {
        EntidadBeneficiaria entidad = guardarEscuela();
        when(ctx.pathParam("id")).thenReturn(entidad.getId().toString());

        controller.deleteEntidadBeneficiaria(ctx);

        assertTrue(entidadesRepository.obtenerTodas().isEmpty());
    }

    @Test
    void postNecesidadRegistraUnaNecesidadRecurrente() {
        EntidadBeneficiaria entidad = guardarEscuela();
        when(ctx.pathParam("id")).thenReturn(entidad.getId().toString());
        when(ctx.bodyAsClass(NecesidadDTO.class)).thenReturn(new NecesidadDTO(
                "Fideos para el comedor", true, Map.of("FIDEOS", 100), "2026-12-01", "SEMANAL"));

        controller.postNecesidades(ctx);

        assertEquals(1, entidad.getNecesidades().size());
        Necesidad necesidad = entidad.getNecesidades().get(0);
        assertEquals(Periodo.SEMANAL, necesidad.getPeriodo());
        assertEquals(LocalDate.of(2026, 12, 1), necesidad.getFechaInicio());
        assertEquals(100, necesidad.getCantidadesRequeridas().get(Subcategoria.FIDEOS));
        verify(ctx).status(HttpStatus.CREATED);
    }

    @Test
    void postNecesidadRecurrenteSinPeriodoDevuelveBadRequest() {
        EntidadBeneficiaria entidad = guardarEscuela();
        when(ctx.pathParam("id")).thenReturn(entidad.getId().toString());
        when(ctx.bodyAsClass(NecesidadDTO.class)).thenReturn(new NecesidadDTO(
                "Fideos para el comedor", true, Map.of("FIDEOS", 100), "2026-12-01", null));

        controller.postNecesidades(ctx);

        assertTrue(entidad.getNecesidades().isEmpty());
        verify(ctx).status(HttpStatus.BAD_REQUEST);
    }

    @Test
    void putNecesidadActualizaLaNecesidad() {
        EntidadBeneficiaria entidad = guardarEscuelaConNecesidad();
        Long idNecesidad = entidad.getNecesidades().get(0).getId();
        when(ctx.pathParam("id")).thenReturn(entidad.getId().toString());
        when(ctx.pathParam("idNecesidad")).thenReturn(idNecesidad.toString());
        when(ctx.bodyAsClass(NecesidadDTO.class)).thenReturn(new NecesidadDTO(
                "Bancos y sillas tras la inundación", false, Map.of("BANCOS", 40, "SILLAS", 40), null, null));

        controller.putNecesidad(ctx);

        assertEquals(1, entidad.getNecesidades().size());
        assertEquals(40, entidad.getNecesidades().get(0).getCantidadesRequeridas().get(Subcategoria.BANCOS));
    }

    @Test
    void deleteNecesidadEliminaLaNecesidad() {
        EntidadBeneficiaria entidad = guardarEscuelaConNecesidad();
        Long idNecesidad = entidad.getNecesidades().get(0).getId();
        when(ctx.pathParam("id")).thenReturn(entidad.getId().toString());
        when(ctx.pathParam("idNecesidad")).thenReturn(idNecesidad.toString());

        controller.deleteNecesidad(ctx);

        assertTrue(entidad.getNecesidades().isEmpty());
    }

    @Test
    void entidadesAdminListaYFiltraConRolAdmin() {
        EntidadBeneficiaria escuela = guardarEscuelaConNecesidad();
        EntidadBeneficiaria comedor = new EntidadBeneficiaria(
                "Comedor Sonrisas", "Av. Mitre 100", "1155556666", List.of("hola@sonrisas.org"));
        comedor.registrarNecesidad(new Necesidad("Almuerzo", true, LocalDate.now(), Periodo.SEMANAL,
                Map.of(Subcategoria.FIDEOS, 50)));
        entidadesRepository.guardar(comedor);

        when(ctx.queryParam("q")).thenReturn("comedor");
        when(ctx.queryParam("subcategoria")).thenReturn("FIDEOS");

        Map<String, Object> model = controller.entidadesAdmin(ctx);

        assertEquals("admin", model.get("rol"));
        assertEquals("entidades", model.get("seccion"));
        assertEquals("Entidades beneficiarias", model.get("titulo"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> entidades = (List<Map<String, Object>>) model.get("entidades");
        assertEquals(1, entidades.size());
        assertEquals(comedor.getId().toString(), entidades.get(0).get("id"));
        assertNotEquals(escuela.getId().toString(), entidades.get(0).get("id"));
    }

    @Test
    void entidadAdminDevuelveDetalleYLanzaNotFoundSiNoExiste() {
        EntidadBeneficiaria escuela = guardarEscuelaConNecesidad();
        when(ctx.pathParam("id")).thenReturn(escuela.getId().toString());

        Map<String, Object> model = controller.entidadAdmin(ctx);

        assertEquals("admin", model.get("rol"));
        assertEquals("entidades", model.get("seccion"));
        assertEquals("Escuela rural N°10", model.get("titulo"));
        @SuppressWarnings("unchecked")
        Map<String, Object> entidad = (Map<String, Object>) model.get("entidad");
        assertEquals("Ruta 5 km 120", entidad.get("direccion"));

        when(ctx.pathParam("id")).thenReturn("999999");
        assertThrows(NotFoundResponse.class, () -> controller.entidadAdmin(ctx));

        when(ctx.pathParam("id")).thenReturn("no-es-numero");
        assertThrows(NotFoundResponse.class, () -> controller.entidadAdmin(ctx));
    }

    @Test
    void plantillasRenderizanTablaAdminYTarjetasDonanteConDetalleCompartido() {
        EntidadBeneficiaria escuela = guardarEscuelaConNecesidad();
        when(ctx.queryParam("q")).thenReturn("");
        when(ctx.queryParam("subcategoria")).thenReturn("");
        when(ctx.pathParam("id")).thenReturn(escuela.getId().toString());
        when(ctx.req().getSession(false)).thenReturn(null);

        JavalinHandlebars renderer = new JavalinHandlebars();

        String tablaAdmin = renderer.render("admin/entidades", controller.entidadesAdmin(ctx), ctx);
        assertTrue(tablaAdmin.contains("<table>"));
        assertTrue(tablaAdmin.contains("action=\"/admin/entidades\""));
        assertTrue(tablaAdmin.contains("href=\"/admin/entidades/" + escuela.getId() + "\""));
        assertTrue(tablaAdmin.contains("href=\"/admin/entidades\" aria-current=\"page\""));

        String detalleAdmin = renderer.render("entidad", controller.entidadAdmin(ctx), ctx);
        assertTrue(detalleAdmin.contains("<a href=\"/admin/entidades\">Entidades beneficiarias</a>"));
        assertTrue(detalleAdmin.contains("Escuela rural N°10"));

        String tarjetasDonante = renderer.render("donante/entidades", controller.entidades(ctx), ctx);
        assertTrue(tarjetasDonante.contains("card-clickeable"));
        assertTrue(tarjetasDonante.contains("action=\"/donante/entidades\""));
        assertTrue(tarjetasDonante.contains("href=\"/donante/entidades/" + escuela.getId() + "\""));

        String detalleDonante = renderer.render("entidad", controller.entidad(ctx), ctx);
        assertTrue(detalleDonante.contains("<a href=\"/donante/entidades\">Entidades beneficiarias</a>"));
    }

    private EntidadBeneficiaria guardarEscuela() {
        EntidadBeneficiaria entidad = new EntidadBeneficiaria(
                "Escuela rural N°10", "Ruta 5 km 120", "1144445555", List.of("direccion@escuela10.edu.ar"));
        entidadesRepository.guardar(entidad);
        return entidad;
    }

    // Ejemplo del enunciado: tras una inundación necesita 30 bancos y 30 sillas
    private EntidadBeneficiaria guardarEscuelaConNecesidad() {
        EntidadBeneficiaria entidad = new EntidadBeneficiaria(
                "Escuela rural N°10", "Ruta 5 km 120", "1144445555", List.of("direccion@escuela10.edu.ar"));
        entidad.registrarNecesidad(new Necesidad("Bancos y sillas tras la inundación", false, null, null,
                Map.of(Subcategoria.BANCOS, 30, Subcategoria.SILLAS, 30)));
        entidadesRepository.guardar(entidad);
        return entidad;
    }
}
