package donaciones.dto;

import java.util.List;

public record EntidadBeneficiariaPatchDTO(
    String razonSocial,
    String direccion,
    Double latitud,
    Double longitud,
    String telefono,
    List<String> correosRepresentantes
) {}
