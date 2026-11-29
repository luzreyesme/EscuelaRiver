package pe.uch.intro_spring_mvc.controller;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import pe.uch.intro_spring_mvc.repository.AlumnoRepository;
import pe.uch.intro_spring_mvc.repository.MatriculaRepository;
import pe.uch.intro_spring_mvc.repository.PagoRepository;

/**
 * Vista de SOLO LECTURA con el contenido de las tablas alumno, matricula y pago.
 * Sirve para comprobar que los datos están guardados en la base (evidencia del informe)
 * sin necesidad de instalar una consola de base de datos. Requiere iniciar sesión.
 */
@Controller
public class BaseDatosController {

    private final AlumnoRepository alumnoRepository;
    private final MatriculaRepository matriculaRepository;
    private final PagoRepository pagoRepository;

    public BaseDatosController(AlumnoRepository alumnoRepository,
                               MatriculaRepository matriculaRepository,
                               PagoRepository pagoRepository) {
        this.alumnoRepository = alumnoRepository;
        this.matriculaRepository = matriculaRepository;
        this.pagoRepository = pagoRepository;
    }

    @GetMapping("/bd")
    public String verTablas(Model model) {
        Sort porId = Sort.by("id");
        model.addAttribute("alumnos", alumnoRepository.findAll(porId));
        model.addAttribute("matriculas", matriculaRepository.findAll(porId));
        model.addAttribute("pagos", pagoRepository.findAll(porId));
        return "bd";
    }
}
