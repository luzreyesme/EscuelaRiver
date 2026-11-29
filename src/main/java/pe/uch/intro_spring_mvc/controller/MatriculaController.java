package pe.uch.intro_spring_mvc.controller;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import pe.uch.intro_spring_mvc.model.Alumno;
import pe.uch.intro_spring_mvc.model.Matricula;
import pe.uch.intro_spring_mvc.model.Pago;
import pe.uch.intro_spring_mvc.service.MatriculaService;

@Controller
public class MatriculaController {

    private static final List<String> DISCIPLINAS = MatriculaService.DISCIPLINAS;
    private static final List<String> ESTADOS_PAGO =
            List.of("PAGO PENDIENTE", "PAGO COMPLETO");
    private static final List<String> VIGENCIAS = List.of(
            "VIGENTE", "POR VENCER", "POR INICIAR", "FINALIZADA", "ANULADA");

    private final MatriculaService matriculaService;

    public MatriculaController(MatriculaService matriculaService) {
        this.matriculaService = matriculaService;
    }

    @GetMapping("/")
    public String inicio() {
        return "redirect:/matriculas";
    }

    // ---------- clases auxiliares para las pantallas ----------

    /** Un pago individual, con los datos de su matrícula (para tablas y reportes). */
    public static class FilaPago {
        private final Matricula matricula;
        private final Pago pago;

        FilaPago(Matricula matricula, Pago pago) {
            this.matricula = matricula;
            this.pago = pago;
        }

        public Integer getMatriculaId() { return matricula.getId(); }
        public String getAlumno() { return matricula.getNombreAlumno(); }
        public String getDni() { return matricula.getDni(); }
        public String getDisciplina() { return matricula.getDisciplina(); }
        public BigDecimal getMonto() { return pago.getMonto(); }
        public LocalDate getFecha() { return pago.getFecha(); }
        public BigDecimal getSaldoMatricula() { return matricula.getSaldoPendiente(); }
        int getIdPago() { return pago.getId() == null ? 0 : pago.getId(); }
    }

    public static class FilaDisciplina {
        private final String disciplina;
        private int pagos;
        private BigDecimal cobrado = BigDecimal.ZERO;
        private BigDecimal porcentaje = BigDecimal.ZERO.setScale(1);

        FilaDisciplina(String disciplina) {
            this.disciplina = disciplina;
        }

        void sumar(BigDecimal monto) {
            pagos++;
            cobrado = cobrado.add(monto);
        }

        void calcularPorcentaje(BigDecimal totalGeneral) {
            porcentaje = porcentaje(cobrado, totalGeneral);
        }

        public String getDisciplina() { return disciplina; }
        public int getPagos() { return pagos; }
        public BigDecimal getCobrado() { return cobrado; }
        public BigDecimal getPorcentaje() { return porcentaje; }
    }

    public static class FilaMes {
        private final String mes;
        private int pagos;
        private BigDecimal cobrado = BigDecimal.ZERO;

        FilaMes(String mes) {
            this.mes = mes;
        }

        void sumar(BigDecimal monto) {
            pagos++;
            cobrado = cobrado.add(monto);
        }

        public String getMes() { return mes; }
        public int getPagos() { return pagos; }
        public BigDecimal getCobrado() { return cobrado; }
    }

    private static BigDecimal porcentaje(BigDecimal parte, BigDecimal total) {
        if (total.signum() == 0) {
            return BigDecimal.ZERO.setScale(1);
        }
        return parte.multiply(BigDecimal.valueOf(100))
                .divide(total, 1, RoundingMode.HALF_UP);
    }

    // ---------- utilidades ----------

    private String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String sinTildes = Normalizer.normalize(
                texto.trim().toLowerCase(), Normalizer.Form.NFD);
        return sinTildes.replaceAll("\\p{M}", "");
    }

    private boolean vacio(String texto) {
        return texto == null || texto.isBlank();
    }

    private String validarPersona(Matricula m) {
        if (vacio(m.getNombreAlumno())) {
            return "El nombre del alumno es obligatorio.";
        }
        if (!m.isDniValido()) {
            return "El DNI debe tener exactamente 8 dígitos numéricos.";
        }
        if (!m.isCelularValido()) {
            return "El celular debe tener 9 dígitos y empezar con 9.";
        }
        if (m.getDisciplina() == null || !DISCIPLINAS.contains(m.getDisciplina())) {
            return "Seleccione una disciplina válida (Fútbol, Vóley o Básquet).";
        }
        return null;
    }

    private String validarMatricula(Matricula m) {
        String error = validarPersona(m);
        if (error != null) {
            return error;
        }
        if (!"NUEVA".equals(m.getTipoMatricula())
                && !"RENOVACION".equals(m.getTipoMatricula())) {
            return "El tipo de matrícula debe ser NUEVA o RENOVACION.";
        }
        if (m.getFechaInicio() == null) {
            return "Debe indicar la fecha de inicio de clases.";
        }
        if (m.getMesesContratados() <= 0) {
            return "Los meses contratados deben ser mayores que cero.";
        }
        if (m.getMontoMensual().signum() <= 0) {
            return "El monto mensual debe ser mayor que cero.";
        }
        if (m.getPagoInicial().signum() < 0
                || m.getPagoInicial().compareTo(m.getMontoTotal()) > 0) {
            return "El pago inicial debe estar entre 0 y el total a pagar.";
        }
        if (matriculaService.existeDuplicado(m.getDni(), m.getDisciplina(), null)) {
            return "Ya existe una matrícula activa de este DNI en "
                    + m.getDisciplina() + ".";
        }
        return null;
    }

    private String volverAlFormulario(Model model, String error,
            Integer renovacionDe) {
        model.addAttribute("error", error);
        model.addAttribute("titulo", renovacionDe != null
                ? "Renovar matrícula" : "Registrar matrícula");
        model.addAttribute("renovacionDe", renovacionDe);
        return "matricula-form";
    }

    private String codificar(String texto) {
        return URLEncoder.encode(texto, StandardCharsets.UTF_8);
    }

    // ---------- segmento MATRÍCULAS ----------

    @GetMapping("/matriculas")
    public String listar(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String disciplina,
            @RequestParam(required = false) String pago,
            @RequestParam(required = false) String vigencia,
            Model model) {

        List<Matricula> matriculas = matriculaService.listarTodas();

        int registradas = 0;
        int conPagoPendiente = 0;
        int porVencer = 0;
        int anuladas = 0;
        Set<String> alumnosActivos = new HashSet<>();

        for (Matricula m : matriculas) {
            if (m.isAnulada()) {
                anuladas++;
                continue;
            }
            registradas++;
            if ("PAGO PENDIENTE".equals(m.getEstadoPago())) {
                conPagoPendiente++;
            }
            if ("POR VENCER".equals(m.getVigencia())) {
                porVencer++;
            }
            if (m.isActiva()) {
                alumnosActivos.add(m.getDni());
            }
        }

        // Las matrículas anuladas se ocultan por defecto; el filtro de vigencia
        // ANULADA (o el enlace "Ver anuladas") las muestra.
        boolean verAnuladas = "ANULADA".equals(vigencia);

        String buscado = normalizar(q);
        List<Matricula> filtradas = new ArrayList<>();
        for (Matricula m : matriculas) {
            if (m.isAnulada() && !verAnuladas) {
                continue;
            }
            if (!buscado.isEmpty()
                    && !normalizar(m.getNombreAlumno()).contains(buscado)
                    && !m.getDni().contains(buscado)) {
                continue;
            }
            if (!vacio(disciplina)
                    && !m.getDisciplina().equalsIgnoreCase(disciplina)) {
                continue;
            }
            if (!vacio(pago) && !m.getEstadoPago().equals(pago)) {
                continue;
            }
            if (!vacio(vigencia) && !m.getVigencia().equals(vigencia)) {
                continue;
            }
            filtradas.add(m);
        }

        model.addAttribute("empresa", "Escuela Deportiva River");
        model.addAttribute("area", "Área Administrativa");
        model.addAttribute("matriculas", filtradas);
        model.addAttribute("totalRegistros", verAnuladas ? anuladas : registradas);
        model.addAttribute("anuladas", anuladas);

        model.addAttribute("registradas", registradas);
        model.addAttribute("alumnosActivos", alumnosActivos.size());
        model.addAttribute("conPagoPendiente", conPagoPendiente);
        model.addAttribute("porVencer", porVencer);

        model.addAttribute("q", q);
        model.addAttribute("disciplina", disciplina);
        model.addAttribute("pago", pago);
        model.addAttribute("vigencia", vigencia);
        model.addAttribute("disciplinas", DISCIPLINAS);
        model.addAttribute("estadosPago", ESTADOS_PAGO);
        model.addAttribute("vigencias", VIGENCIAS);
        return "matriculas";
    }

    // ---------- segmento PAGOS ----------

    @GetMapping("/pagos")
    public String panelPagos(Model model) {
        BigDecimal cobrado = BigDecimal.ZERO;
        BigDecimal porCobrar = BigDecimal.ZERO;
        BigDecimal cobradoMes = BigDecimal.ZERO;
        YearMonth mesActual = YearMonth.now();
        List<FilaPago> pagos = new ArrayList<>();
        List<Matricula> conSaldo = new ArrayList<>();

        for (Matricula m : matriculaService.listarTodas()) {
            if (m.isAnulada()) {
                continue;
            }
            cobrado = cobrado.add(m.getMontoPagado());
            porCobrar = porCobrar.add(m.getSaldoPendiente());
            if ("PAGO PENDIENTE".equals(m.getEstadoPago())) {
                conSaldo.add(m);
            }
            for (Pago p : m.getPagos()) {
                pagos.add(new FilaPago(m, p));
                if (YearMonth.from(p.getFecha()).equals(mesActual)) {
                    cobradoMes = cobradoMes.add(p.getMonto());
                }
            }
        }

        pagos.sort(Comparator.comparing(FilaPago::getFecha)
                .thenComparingInt(FilaPago::getIdPago).reversed());

        model.addAttribute("cobrado", cobrado);
        model.addAttribute("porCobrar", porCobrar);
        model.addAttribute("cobradoMes", cobradoMes);
        model.addAttribute("conPagoPendiente", conSaldo.size());
        model.addAttribute("matriculasConSaldo", conSaldo);
        model.addAttribute("ultimosPagos", pagos.subList(0, Math.min(10, pagos.size())));
        return "pagos";
    }

    // ---------- registro de matrícula ----------

    @GetMapping("/matriculas/nueva")
    public String mostrarFormulario(Model model) {
        model.addAttribute("matricula", new Matricula());
        model.addAttribute("titulo", "Registrar matrícula");
        return "matricula-form";
    }

    @PostMapping("/matriculas/guardar")
    public String guardar(@ModelAttribute Matricula matricula,
            @RequestParam(required = false) Integer renovacionDe,
            Model model) {

        // En una renovación el alumno ya debe existir: sus datos personales
        // no se escriben, se toman de la ficha registrada.
        if ("RENOVACION".equals(matricula.getTipoMatricula())) {
            Alumno ficha = matriculaService.buscarAlumnoPorDni(matricula.getDni());
            if (ficha == null) {
                return volverAlFormulario(model,
                        "Para renovar, busque y seleccione un alumno ya registrado.",
                        renovacionDe);
            }
            matricula.setNombreAlumno(ficha.getNombre());
            matricula.setCelular(ficha.getCelular());
        }

        String error = validarMatricula(matricula);
        if (error != null) {
            return volverAlFormulario(model, error, renovacionDe);
        }

        matriculaService.guardarNueva(matricula, renovacionDe);
        return "redirect:/matriculas";
    }

    /** Búsqueda de alumnos ya registrados (para renovar). Devuelve JSON. */
    @GetMapping("/alumnos/buscar")
    @ResponseBody
    public List<Map<String, Object>> buscarAlumnos(@RequestParam String q) {
        List<Map<String, Object>> lista = new ArrayList<>();
        for (Matricula m : matriculaService.ultimasMatriculasDeAlumnos(q)) {
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("nombre", m.getNombreAlumno());
            fila.put("dni", m.getDni());
            fila.put("celular", m.getCelular());
            fila.put("disciplina", m.getDisciplina());
            fila.put("meses", m.getMesesContratados());
            fila.put("monto", m.getMontoMensual());
            fila.put("fechaFin", m.getFechaFin() == null ? "" : m.getFechaFin().toString());
            // Si su última matrícula ya terminó y no fue renovada, esta nueva la reemplaza.
            boolean reemplaza = "FINALIZADA".equals(m.getVigencia()) && !m.isRenovada();
            fila.put("renovacionDe", reemplaza ? m.getId() : null);
            lista.add(fila);
        }
        return lista;
    }

    // ---------- pagos e historial ----------

    @PostMapping("/pagos")
    public String procesarPago(@RequestParam(required = false) Integer matriculaId,
            @RequestParam(required = false) BigDecimal monto) {
        if (matriculaId == null) {
            return "redirect:/pagos?errorPago=" + codificar("Seleccione una matrícula.");
        }
        try {
            matriculaService.registrarPago(matriculaId, monto);
        } catch (IllegalArgumentException e) {
            return "redirect:/pagos?errorPago=" + codificar(e.getMessage());
        }
        return "redirect:/pagos?okPago=1";
    }

    @GetMapping("/matriculas/{id}/pago")
    public String mostrarPago(@PathVariable int id, Model model) {
        Matricula matricula = matriculaService.buscarPorId(id);
        if (matricula == null || matricula.isAnulada()) {
            return "redirect:/matriculas";
        }
        model.addAttribute("matricula", matricula);
        return "pago-form";
    }

    @PostMapping("/matriculas/{id}/pago")
    public String registrarPago(@PathVariable int id,
            @RequestParam BigDecimal monto, Model model) {
        Matricula matricula = matriculaService.buscarPorId(id);
        if (matricula == null) {
            return "redirect:/matriculas";
        }
        try {
            matriculaService.registrarPago(id, monto);
        } catch (IllegalArgumentException e) {
            model.addAttribute("matricula", matricula);
            model.addAttribute("error", e.getMessage());
            return "pago-form";
        }
        return "redirect:/matriculas/" + id + "/historial";
    }

    @GetMapping("/matriculas/{id}/historial")
    public String verHistorial(@PathVariable int id, Model model) {
        Matricula matricula = matriculaService.buscarPorId(id);
        if (matricula == null) {
            return "redirect:/matriculas";
        }
        model.addAttribute("matricula", matricula);
        return "historial";
    }

    // ---------- segmento REPORTES: reporte de cobros con filtros ----------

    @GetMapping("/reportes/cobros")
    public String reporteCobros(
            @RequestParam(required = false) String mes,
            @RequestParam(required = false) String alumno,
            @RequestParam(required = false) String disciplina,
            Model model) {

        // mes llega como "yyyy-MM" desde <input type="month">
        YearMonth mesFiltro = null;
        String errorMes = null;
        if (!vacio(mes)) {
            try {
                mesFiltro = YearMonth.parse(mes.trim());
            } catch (java.time.format.DateTimeParseException e) {
                errorMes = "El mes indicado no es válido; se muestran todos los meses.";
            }
        }
        String buscado = normalizar(alumno);

        Map<String, FilaDisciplina> porDisciplina = new LinkedHashMap<>();
        for (String d : DISCIPLINAS) {
            porDisciplina.put(d, new FilaDisciplina(d));
        }
        Map<YearMonth, FilaMes> porMes = new TreeMap<>();
        DateTimeFormatter formatoMes =
                DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("es-ES"));

        List<FilaPago> detalle = new ArrayList<>();
        Set<String> alumnosConPago = new HashSet<>();
        Set<String> nombresAlumnos = new java.util.TreeSet<>();
        BigDecimal cobradoGeneral = BigDecimal.ZERO;
        BigDecimal saldoPendiente = BigDecimal.ZERO;

        for (Matricula m : matriculaService.listarTodas()) {
            if (m.isAnulada()) {
                continue;
            }
            nombresAlumnos.add(m.getNombreAlumno());

            // filtros de alumno (nombre o DNI) y disciplina
            if (!buscado.isEmpty()
                    && !normalizar(m.getNombreAlumno()).contains(buscado)
                    && !m.getDni().contains(buscado)) {
                continue;
            }
            if (!vacio(disciplina) && !m.getDisciplina().equalsIgnoreCase(disciplina)) {
                continue;
            }
            saldoPendiente = saldoPendiente.add(m.getSaldoPendiente());

            for (Pago p : m.getPagos()) {
                // filtro de mes: solo pagos hechos en ese mes
                if (mesFiltro != null && !YearMonth.from(p.getFecha()).equals(mesFiltro)) {
                    continue;
                }
                detalle.add(new FilaPago(m, p));
                alumnosConPago.add(m.getDni());
                cobradoGeneral = cobradoGeneral.add(p.getMonto());

                porDisciplina.computeIfAbsent(m.getDisciplina(), FilaDisciplina::new)
                        .sumar(p.getMonto());
                porMes.computeIfAbsent(YearMonth.from(p.getFecha()), k -> {
                    String texto = k.format(formatoMes);
                    return new FilaMes(
                            Character.toUpperCase(texto.charAt(0)) + texto.substring(1));
                }).sumar(p.getMonto());
            }
        }

        for (FilaDisciplina f : porDisciplina.values()) {
            f.calcularPorcentaje(cobradoGeneral);
        }
        detalle.sort(Comparator.comparing(FilaPago::getFecha)
                .thenComparingInt(FilaPago::getIdPago).reversed());

        BigDecimal promedio = detalle.isEmpty() ? BigDecimal.ZERO.setScale(2)
                : cobradoGeneral.divide(BigDecimal.valueOf(detalle.size()), 2, RoundingMode.HALF_UP);

        model.addAttribute("detalle", detalle);
        model.addAttribute("porDisciplina", new ArrayList<>(porDisciplina.values()));
        model.addAttribute("porMes", new ArrayList<>(porMes.values()));
        model.addAttribute("totalPagos", detalle.size());
        model.addAttribute("alumnosConPago", alumnosConPago.size());
        model.addAttribute("cobradoGeneral", cobradoGeneral);
        model.addAttribute("promedioPago", promedio);
        model.addAttribute("saldoPendiente", saldoPendiente);

        model.addAttribute("mes", mesFiltro == null ? "" : mesFiltro.toString());
        model.addAttribute("alumno", alumno);
        model.addAttribute("disciplina", disciplina);
        model.addAttribute("disciplinas", DISCIPLINAS);
        model.addAttribute("nombresAlumnos", nombresAlumnos);
        model.addAttribute("hayFiltros", mesFiltro != null || !buscado.isEmpty() || !vacio(disciplina));
        model.addAttribute("errorMes", errorMes);
        return "reporte-cobros";
    }

    // ---------- renovación ----------

    @GetMapping("/matriculas/{id}/renovar")
    public String renovar(@PathVariable int id, Model model) {
        Matricula anterior = matriculaService.buscarPorId(id);
        if (anterior == null || anterior.isRenovada()
                || !"FINALIZADA".equals(anterior.getVigencia())) {
            return "redirect:/matriculas";
        }

        Matricula nueva = new Matricula();
        nueva.setTipoMatricula("RENOVACION");
        nueva.setNombreAlumno(anterior.getNombreAlumno());
        nueva.setDni(anterior.getDni());
        nueva.setCelular(anterior.getCelular());
        nueva.setDisciplina(anterior.getDisciplina());
        nueva.setFechaInicio(anterior.getFechaFin());
        nueva.setMesesContratados(anterior.getMesesContratados());
        nueva.setMontoMensual(anterior.getMontoMensual());

        model.addAttribute("matricula", nueva);
        model.addAttribute("titulo", "Renovar matrícula");
        model.addAttribute("renovacionDe", id);
        return "matricula-form";
    }

    // ---------- edición y anulación ----------

    @GetMapping("/matriculas/{id}/editar")
    public String mostrarEdicion(@PathVariable int id, Model model) {
        Matricula matricula = matriculaService.buscarPorId(id);
        if (matricula == null || matricula.isAnulada()) {
            return "redirect:/matriculas";
        }
        model.addAttribute("matricula", matricula);
        return "editar-form";
    }

    @PostMapping("/matriculas/{id}/editar")
    public String guardarEdicion(@PathVariable int id,
            @ModelAttribute Matricula datos, Model model) {
        Matricula existente = matriculaService.buscarPorId(id);
        if (existente == null || existente.isAnulada()) {
            return "redirect:/matriculas";
        }

        String error = validarPersona(datos);
        if (error == null) {
            Alumno otra = matriculaService.buscarAlumnoPorDni(datos.getDni());
            if (otra != null && !otra.getId().equals(existente.getAlumno().getId())) {
                error = "Ya existe otro alumno registrado con el DNI "
                        + datos.getDni() + ".";
            }
        }
        if (error == null && existente.isActiva()
                && matriculaService.existeDuplicado(datos.getDni(), datos.getDisciplina(), existente)) {
            error = "Ya existe otra matrícula activa de este DNI en "
                    + datos.getDisciplina() + ".";
        }
        if (error != null) {
            datos.setId(id);
            model.addAttribute("matricula", datos);
            model.addAttribute("error", error);
            return "editar-form";
        }

        matriculaService.actualizarDatosPersonales(id, datos);
        return "redirect:/matriculas";
    }

    // Ícono de basura: borra la matrícula si no tiene pagos; si tiene, solo la anula.
    @PostMapping("/matriculas/{id}/quitar")
    public String quitar(@PathVariable int id) {
        matriculaService.quitar(id);
        return "redirect:/matriculas";
    }
}
