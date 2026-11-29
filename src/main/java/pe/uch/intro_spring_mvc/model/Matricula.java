package pe.uch.intro_spring_mvc.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import jakarta.persistence.*;
import org.springframework.format.annotation.DateTimeFormat;

@Entity
@Table(name = "matricula")
public class Matricula {

    public static final int DIAS_ALERTA_VENCIMIENTO = 7;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "tipo_matricula", nullable = false, length = 20)
    private String tipoMatricula;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "alumno_id", nullable = false)
    private Alumno alumno;

    @Column(nullable = false, length = 40)
    private String disciplina;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @Column(name = "fecha_inicio", nullable = false)
    private LocalDate fechaInicio;

    @Column(name = "meses_contratados", nullable = false)
    private int mesesContratados;

    @Column(name = "monto_mensual", nullable = false, precision = 10, scale = 2)
    private BigDecimal montoMensual = BigDecimal.ZERO;

    @Transient
    private BigDecimal pagoInicial = BigDecimal.ZERO;

    @OneToMany(mappedBy = "matricula", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("fecha ASC, id ASC")
    private List<Pago> pagos = new ArrayList<>();

    @Column(nullable = false)
    private boolean anulada;

    @Column(nullable = false)
    private boolean renovada;

    public Matricula() {
    }

    public Matricula(String tipoMatricula, Alumno alumno, String disciplina,
            LocalDate fechaInicio, int mesesContratados,
            BigDecimal montoMensual) {
        this.tipoMatricula = tipoMatricula;
        this.alumno = alumno;
        this.disciplina = disciplina;
        this.fechaInicio = fechaInicio;
        this.mesesContratados = mesesContratados;
        this.montoMensual = montoMensual == null ? BigDecimal.ZERO : montoMensual;
    }

    public BigDecimal getMontoTotal() {
        return montoMensual.multiply(BigDecimal.valueOf(mesesContratados));
    }

    public BigDecimal getMontoPagado() {
        BigDecimal suma = BigDecimal.ZERO;
        for (Pago pago : pagos) {
            suma = suma.add(pago.getMonto());
        }
        return suma;
    }

    public BigDecimal getSaldoPendiente() {
        return getMontoTotal().subtract(getMontoPagado());
    }

    public String getEstadoPago() {
        return getSaldoPendiente().signum() <= 0 ? "PAGO COMPLETO" : "PAGO PENDIENTE";
    }

    public void registrarPago(LocalDate fecha, BigDecimal abono) {
        if (anulada) {
            throw new IllegalArgumentException(
                    "No se pueden registrar pagos en una matrícula anulada.");
        }
        if (abono == null || abono.signum() <= 0) {
            throw new IllegalArgumentException(
                    "El pago debe ser mayor que cero.");
        }
        BigDecimal monto = abono.setScale(2, RoundingMode.HALF_UP);
        if (monto.compareTo(getSaldoPendiente()) > 0) {
            throw new IllegalArgumentException(
                    "El pago no puede superar el saldo pendiente.");
        }
        pagos.add(new Pago(this, fecha, monto));
    }

    public void registrarPago(BigDecimal abono) {
        registrarPago(LocalDate.now(), abono);
    }

    public LocalDate getFechaFin() {
        if (fechaInicio == null) {
            return null;
        }
        return fechaInicio.plusMonths(mesesContratados);
    }

    public long getDiasRestantes() {
        if (fechaInicio == null) {
            return 0;
        }
        return ChronoUnit.DAYS.between(LocalDate.now(), getFechaFin());
    }

    public String getVigencia() {
        if (anulada) {
            return "ANULADA";
        }
        if (fechaInicio == null) {
            return "SIN FECHA";
        }
        LocalDate hoy = LocalDate.now();
        if (hoy.isBefore(fechaInicio)) {
            return "POR INICIAR";
        }
        if (!hoy.isBefore(getFechaFin())) {
            return "FINALIZADA";
        }
        if (getDiasRestantes() <= DIAS_ALERTA_VENCIMIENTO) {
            return "POR VENCER";
        }
        return "VIGENTE";
    }

    public boolean isActiva() {
        return !anulada && !"FINALIZADA".equals(getVigencia());
    }

    public boolean isDniValido() {
        String dni = getDni();
        return dni != null && dni.matches("\\d{8}");
    }

    public boolean isCelularValido() {
        String celular = getCelular();
        return celular != null && celular.matches("9\\d{8}");
    }

    public String getEnlaceWhatsApp() {
        if (!isCelularValido()) {
            return null;
        }
        StringBuilder mensaje = new StringBuilder()
                .append("Hola, le escribimos de la Escuela Deportiva River. ")
                .append("La matrícula de ").append(getNombreAlumno())
                .append(" en ").append(disciplina);
        if (getFechaFin() != null) {
            mensaje.append(" vence el ")
                    .append(getFechaFin().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        } else {
            mensaje.append(" está por vencer");
        }
        mensaje.append(".");
        if (getSaldoPendiente().signum() > 0) {
            mensaje.append(" Queda un saldo pendiente de S/ ")
                    .append(getSaldoPendiente().setScale(2, RoundingMode.HALF_UP).toPlainString())
                    .append(".");
        }
        mensaje.append(" ¿Desea renovarla?");
        String texto = URLEncoder.encode(mensaje.toString(), StandardCharsets.UTF_8)
                .replace("+", "%20");
        return "https://wa.me/51" + getCelular() + "?text=" + texto;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getTipoMatricula() { return tipoMatricula; }
    public void setTipoMatricula(String tipoMatricula) {
        this.tipoMatricula = tipoMatricula;
    }

    public Alumno getAlumno() { return alumno; }
    public void setAlumno(Alumno alumno) { this.alumno = alumno; }

    private Alumno asegurarAlumno() {
        if (alumno == null) {
            alumno = new Alumno();
        }
        return alumno;
    }

    public String getNombreAlumno() {
        return alumno == null ? null : alumno.getNombre();
    }
    public void setNombreAlumno(String nombreAlumno) {
        asegurarAlumno().setNombre(nombreAlumno);
    }

    public String getDni() { return alumno == null ? null : alumno.getDni(); }
    public void setDni(String dni) { asegurarAlumno().setDni(dni); }

    public String getCelular() { return alumno == null ? null : alumno.getCelular(); }
    public void setCelular(String celular) { asegurarAlumno().setCelular(celular); }

    public String getDisciplina() { return disciplina; }
    public void setDisciplina(String disciplina) { this.disciplina = disciplina; }

    public LocalDate getFechaInicio() { return fechaInicio; }
    public void setFechaInicio(LocalDate fechaInicio) {
        this.fechaInicio = fechaInicio;
    }

    public int getMesesContratados() { return mesesContratados; }
    public void setMesesContratados(int mesesContratados) {
        this.mesesContratados = mesesContratados;
    }

    public BigDecimal getMontoMensual() { return montoMensual; }
    public void setMontoMensual(BigDecimal montoMensual) {
        this.montoMensual = montoMensual == null ? BigDecimal.ZERO : montoMensual;
    }

    public BigDecimal getPagoInicial() { return pagoInicial; }
    public void setPagoInicial(BigDecimal pagoInicial) {
        this.pagoInicial = pagoInicial == null ? BigDecimal.ZERO : pagoInicial;
    }

    public List<Pago> getPagos() { return Collections.unmodifiableList(pagos); }

    public boolean isAnulada() { return anulada; }
    public void setAnulada(boolean anulada) { this.anulada = anulada; }

    public boolean isRenovada() { return renovada; }
    public void setRenovada(boolean renovada) { this.renovada = renovada; }
}
