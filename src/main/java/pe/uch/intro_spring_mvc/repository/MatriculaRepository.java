package pe.uch.intro_spring_mvc.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.uch.intro_spring_mvc.model.Matricula;

public interface MatriculaRepository extends JpaRepository<Matricula, Integer> {
    List<Matricula> findByAlumnoDni(String dni);
    List<Matricula> findAllByOrderByIdAsc();
}
