package pe.uch.intro_spring_mvc.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.uch.intro_spring_mvc.model.Alumno;

public interface AlumnoRepository extends JpaRepository<Alumno, Integer> {
    Optional<Alumno> findByDni(String dni);
    List<Alumno> findTop8ByNombreContainingIgnoreCaseOrDniContaining(String nombre, String dni);
}
