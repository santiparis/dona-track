package donaciones.controller;

import donaciones.domain.Donacion;
import donaciones.domain.EstadoDonacion;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

public class DonacionDepositoDTO {
  private final String id;
  private final String bien;
  private final String fotoBienUrl;
  private final String cantidad;
  private final String donante;
  private final String ingreso;
  private final String vence;
  private final String vencimiento;
  private final boolean proximo;
  private final boolean fallida;

  public DonacionDepositoDTO(Donacion donacion) {
    DateTimeFormatter formatoFecha = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    this.id = donacion.getId().toString();
    this.bien = donacion.getBien().getSubcategoria().nombre();
    this.fotoBienUrl = DonacionController.esFotoBlob(donacion.getBien().getFoto())
        ? "/admin/donaciones/" + donacion.getId() + "/foto-bien" : Objects.toString(donacion.getBien().getFoto(), "");
    this.cantidad = donacion.getBien().getCantidad() + " " + donacion.getBien().getUnidad();
    this.donante = donacion.getDonante().getNombre();
    this.ingreso = donacion.getFecha().format(formatoFecha);
    this.vence = donacion.getBien().getVencimiento() == null ? "—" : donacion.getBien().getVencimiento().format(formatoFecha);
    // VENCIDA: ya marcada; NO_APLICA: no es perecedero; vacío: se puede marcar
    this.vencimiento = donacion.getEstado() == EstadoDonacion.VENCIDA ? "VENCIDA"
        : donacion.getBien().getVencimiento() == null ? "NO_APLICA" : "";
    // Aviso hasta que la administradora la marque
    this.proximo = donacion.getEstado() != EstadoDonacion.VENCIDA && donacion.getBien().proximoAVencer();
    this.fallida = donacion.getEstado() == EstadoDonacion.ENTREGA_FALLIDA;
  }

  public String getId() { return id; }
  public String getBien() { return bien; }
  public String getFotoBienUrl() { return fotoBienUrl; }
  public String getCantidad() { return cantidad; }
  public String getDonante() { return donante; }
  public String getIngreso() { return ingreso; }
  public String getVence() { return vence; }
  public String getVencimiento() { return vencimiento; }
  public boolean isProximo() { return proximo; }
  public boolean isFallida() { return fallida; }
}
