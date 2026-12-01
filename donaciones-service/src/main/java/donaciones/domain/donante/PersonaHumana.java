package donaciones.domain.donante;

import donaciones.domain.notificacion.Contacto;
import java.util.List;
import javax.persistence.*;

@Entity
@Table(name = "persona_humana")
@PrimaryKeyJoinColumn(name = "persona_id")
public class PersonaHumana extends Persona {
    @Column(name = "apellido") private String apellido;
    @Column(name = "edad") private Integer edad;
    @Enumerated(EnumType.STRING) @Column(name = "genero") private Genero genero;
    @Column(name = "direccion") private String direccion;

    protected PersonaHumana() { }

    public PersonaHumana(
        String nombre,
        String apellido,
        Integer edad,
        TipoDoc tipoDoc,
        String documento,
        Genero genero,
        String direccion,
        List<Contacto> contactos,
        Contacto medioPredeterminado,
        Usuario usuario
    ) {
        super(tipoDoc, documento, nombre, contactos, medioPredeterminado, usuario);
        this.apellido = apellido;
        this.edad = edad;
        this.genero = genero;
        this.direccion = direccion;
    }

    public String getApellido() {
        return apellido;
    }

    public Integer getEdad() {
        return edad;
    }

    public Genero getGenero() {
        return genero;
    }

    public String getDireccion() {
        return direccion;
    }

    // Lo que la persona puede cambiar desde Mis datos. A diferencia de la actualización parcial, un nulo borra el dato
    public void actualizarPerfil(Integer edad, Genero genero, String direccion) {
        this.edad = edad;
        this.genero = genero;
        this.direccion = direccion;
    }

    @Override
    public void actualizarseDesde(Persona personaConNuevosDatos) {
        if (personaConNuevosDatos instanceof PersonaHumana nuevosDatos) {
          super.actualizarDatosComunes(nuevosDatos);
            this.apellido = nuevosDatos.getApellido();
            this.edad = nuevosDatos.getEdad();
            this.genero = nuevosDatos.getGenero();
            this.direccion = nuevosDatos.getDireccion();
        } else {
            throw new IllegalArgumentException("Incompatibilidad de tipos: no se puede actualizar una PersonaHumana con datos de PersonaJuridica");
        }
    }

    @Override
    protected void actualizarDatosPropios(String apellido, Integer edad, String direccion, String rubro) {
        if (apellido != null) {
            this.apellido = apellido;
        }
        if (edad != null) {
            this.edad = edad;
        }
        if (direccion != null) {
            this.direccion = direccion;
        }
    }
}
