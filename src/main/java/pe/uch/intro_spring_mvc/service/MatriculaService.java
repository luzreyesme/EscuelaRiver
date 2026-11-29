package pe.uch.intro_spring_mvc.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.uch.intro_spring_mvc.model.Alumno;
import pe.uch.intro_spring_mvc.model.Matricula;
import pe.uch.intro_spring_mvc.repository.AlumnoRepository;
import pe.uch.intro_spring_mvc.repository.MatriculaRepository;

@Service
public class MatriculaService {

    public static final List<String> DISCIPLINAS =
            List.of("Fútbol", "Vóley", "Básquet");

    private final MatriculaRepository matriculaRepository;
    private final AlumnoRepository alumnoRepository;

    public MatriculaService(MatriculaRepository matriculaRepository,
                            AlumnoRepository alumnoRepository) {
        this.matriculaRepository = matriculaRepository;
        this.alumnoRepository = alumnoRepository;
    }

    public List<Matricula> listarTodas() {
        return matriculaRepository.findAllByOrderByIdAsc();
    }

    public Matricula buscarPorId(Integer id) {
        if (id == null) {
            return null;
        }
        return matriculaRepository.findById(id).orElse(null);
    }

    public Alumno buscarAlumnoPorDni(String dni) {
        if (dni == null) {
            return null;
        }
        return alumnoRepository.findByDni(dni).orElse(null);
    }

    /**
     * Para renovar: busca alumnos ya registrados por nombre o DNI y devuelve,
     * de cada uno, su matrícula más reciente (no anulada).
     */
    @Transactional(readOnly = true)
    public List<Matricula> ultimasMatriculasDeAlumnos(String texto) {
        String q = texto == null ? "" : texto.trim();
        List<Matricula> resultado = new ArrayList<>();
        if (q.length() < 2) {
            return resultado;
        }
        for (Alumno a : alumnoRepository
                .findTop8ByNombreContainingIgnoreCaseOrDniContaining(q, q)) {
            Matricula ultima = null;
            for (Matricula m : matriculaRepository.findByAlumnoDni(a.getDni())) {
                if (!m.isAnulada() && (ultima == null || esMasReciente(m, ultima))) {
                    ultima = m;
                }
            }
            if (ultima != null) {
                resultado.add(ultima);
            }
        }
        return resultado;
    }

    private static boolean esMasReciente(Matricula a, Matricula b) {
        LocalDate fa = a.getFechaInicio();
        LocalDate fb = b.getFechaInicio();
        if (fa == null || fb == null) {
            return fa != null || (fb == null && a.getId() > b.getId());
        }
        int c = fa.compareTo(fb);
        return c > 0 || (c == 0 && a.getId() > b.getId());
    }

    public boolean existeDuplicado(String dni, String disciplina, Matricula excluir) {
        for (Matricula m : matriculaRepository.findByAlumnoDni(dni)) {
            if ((excluir != null && m.getId() != null && m.getId().equals(excluir.getId()))
                    || !m.isActiva()) {
                continue;
            }
            if (m.getDisciplina().equalsIgnoreCase(disciplina)) {
                return true;
            }
        }
        return false;
    }

    @Transactional
    public Matricula guardarNueva(Matricula matricula, Integer renovacionDe) {
        Alumno datos = matricula.getAlumno();
        Alumno alumno = alumnoRepository.findByDni(datos.getDni())
                .map(existente -> {
                    existente.setNombre(datos.getNombre());
                    existente.setCelular(datos.getCelular());
                    return alumnoRepository.save(existente);
                })
                .orElseGet(() -> alumnoRepository.save(
                        new Alumno(datos.getNombre(), datos.getDni(), datos.getCelular())));

        matricula.setAlumno(alumno);

        if (matricula.getPagoInicial() != null && matricula.getPagoInicial().signum() > 0) {
            matricula.registrarPago(LocalDate.now(), matricula.getPagoInicial());
        }

        Matricula guardada = matriculaRepository.save(matricula);

        if (renovacionDe != null) {
            matriculaRepository.findById(renovacionDe).ifPresent(anterior -> {
                anterior.setRenovada(true);
                matriculaRepository.save(anterior);
            });
        }

        return guardada;
    }

    @Transactional
    public void registrarPago(Integer matriculaId, BigDecimal monto) {
        Matricula matricula = buscarPorId(matriculaId);
        if (matricula == null) {
            throw new IllegalArgumentException("Seleccione una matrícula válida.");
        }
        matricula.registrarPago(monto);
        matriculaRepository.save(matricula);
    }

    @Transactional
    public void actualizarDatosPersonales(Integer id, Matricula datos) {
        Matricula existente = buscarPorId(id);
        if (existente == null || existente.isAnulada()) {
            return;
        }
        Alumno ficha = existente.getAlumno();
        ficha.setNombre(datos.getNombreAlumno());
        ficha.setDni(datos.getDni());
        ficha.setCelular(datos.getCelular());
        alumnoRepository.save(ficha);

        existente.setDisciplina(datos.getDisciplina());
        matriculaRepository.save(existente);
    }

    /**
     * Quita una matrícula del listado (ícono de basura):
     * - Sin pagos registrados: se BORRA definitivamente (fue un error de registro).
     * - Con pagos registrados: solo se ANULA, para conservar el historial del dinero cobrado.
     *
     * @return true si se borró; false si solo se anuló.
     */
    @Transactional
    public boolean quitar(Integer id) {
        Matricula matricula = buscarPorId(id);
        if (matricula == null) {
            return false;
        }

        if (!matricula.getPagos().isEmpty()) {
            matricula.setAnulada(true);
            matriculaRepository.save(matricula);
            return false;
        }

        Alumno alumno = matricula.getAlumno();

        // Si era una renovación, la matrícula anterior vuelve a poder renovarse.
        for (Matricula anterior : matriculaRepository.findByAlumnoDni(alumno.getDni())) {
            if (anterior.isRenovada()
                    && !anterior.getId().equals(matricula.getId())
                    && anterior.getDisciplina().equalsIgnoreCase(matricula.getDisciplina())
                    && anterior.getFechaFin() != null
                    && anterior.getFechaFin().equals(matricula.getFechaInicio())) {
                anterior.setRenovada(false);
                matriculaRepository.save(anterior);
            }
        }

        matriculaRepository.delete(matricula);

        // Si el alumno no tiene más matrículas, su ficha también se elimina.
        if (matriculaRepository.findByAlumnoDni(alumno.getDni()).isEmpty()) {
            alumnoRepository.delete(alumno);
        }
        return true;
    }
}
