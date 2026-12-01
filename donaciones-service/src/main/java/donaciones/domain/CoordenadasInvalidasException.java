package donaciones.domain;

public class CoordenadasInvalidasException extends IllegalArgumentException {
    public CoordenadasInvalidasException(String mensaje) {
        super(mensaje);
    }
}
