package pe.uch.intro_spring_mvc.config;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import pe.uch.intro_spring_mvc.model.Alumno;
import pe.uch.intro_spring_mvc.model.Matricula;
import pe.uch.intro_spring_mvc.model.Usuario;
import pe.uch.intro_spring_mvc.repository.AlumnoRepository;
import pe.uch.intro_spring_mvc.repository.MatriculaRepository;
import pe.uch.intro_spring_mvc.repository.UsuarioRepository;

@Component
public class DatosIniciales implements CommandLineRunner {

    private final AlumnoRepository alumnoRepository;
    private final MatriculaRepository matriculaRepository;
    private final UsuarioRepository usuarioRepository;
    private final String adminUsuario;
    private final String adminClave;

    public DatosIniciales(AlumnoRepository alumnoRepository,
                          MatriculaRepository matriculaRepository,
                          UsuarioRepository usuarioRepository,
                          @Value("${river.admin.usuario:admin}") String adminUsuario,
                          @Value("${river.admin.clave:admin123}") String adminClave) {
        this.alumnoRepository = alumnoRepository;
        this.matriculaRepository = matriculaRepository;
        this.usuarioRepository = usuarioRepository;
        this.adminUsuario = adminUsuario;
        this.adminClave = adminClave;
    }

    @Override
    @Transactional
    public void run(String... args) {
        // Usuario para iniciar sesión (solo si todavía no existe ninguno)
        if (usuarioRepository.count() == 0) {
            usuarioRepository.save(new Usuario(adminUsuario, "Administradora", adminClave));
        }

        if (matriculaRepository.count() > 0) {
            return; // ya existen registros en la base de datos
        }

        Alumno anaAlumno = alumnoRepository.save(new Alumno("Ana Torres", "70123456", "987654321"));
        Matricula ana = new Matricula("NUEVA", anaAlumno, "Fútbol",
                LocalDate.of(2026, 9, 1), 3, new BigDecimal("100.00"));
        ana.registrarPago(LocalDate.of(2026, 9, 1), new BigDecimal("60.00"));
        ana.registrarPago(LocalDate.of(2026, 9, 15), new BigDecimal("40.00"));
        matriculaRepository.save(ana);

        Alumno luisAlumno = alumnoRepository.save(new Alumno("Luis Pérez", "71234567", "912345678"));
        Matricula luis = new Matricula("RENOVACION", luisAlumno, "Vóley",
                LocalDate.of(2026, 8, 1), 1, new BigDecimal("50.00"));
        luis.registrarPago(LocalDate.of(2026, 8, 1), new BigDecimal("50.00"));
        matriculaRepository.save(luis);

        Alumno carlosAlumno = alumnoRepository.save(new Alumno("Carlos Ruiz", "72345678", "923456789"));
        LocalDate inicioCarlos = LocalDate.now().minusMonths(1).plusDays(4);
        Matricula carlos = new Matricula("NUEVA", carlosAlumno, "Básquet",
                inicioCarlos, 1, new BigDecimal("60.00"));
        carlos.registrarPago(inicioCarlos, new BigDecimal("30.00"));
        matriculaRepository.save(carlos);
    }
}
