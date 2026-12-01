package donaciones.dto;

import java.util.List;

public record EntidadBeneficiariaDTO(
   String razonSocial,
   String direccion,
   Double latitud,
   Double longitud,
   String telefono,
   List<String> correosRepresentantes
) {}
