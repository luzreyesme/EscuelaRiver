package pe.uch.intro_spring_mvc.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import pe.uch.intro_spring_mvc.config.LoginConfig;
import pe.uch.intro_spring_mvc.model.Usuario;
import pe.uch.intro_spring_mvc.repository.UsuarioRepository;

@Controller
public class LoginController {

    private final UsuarioRepository usuarioRepository;

    public LoginController(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @GetMapping("/login")
    public String mostrarLogin(HttpSession sesion) {
        if (sesion.getAttribute(LoginConfig.SESION_USUARIO) != null) {
            return "redirect:/matriculas";
        }
        return "login";
    }

    @PostMapping("/login")
    public String iniciarSesion(@RequestParam String username,
            @RequestParam String password,
            HttpServletRequest request, Model model) {
        Usuario usuario = usuarioRepository.findByUsername(username.trim()).orElse(null);
        if (usuario == null || !usuario.claveCorrecta(password)) {
            model.addAttribute("error", "Usuario o contraseña incorrectos.");
            model.addAttribute("username", username);
            return "login";
        }
        HttpSession anterior = request.getSession(false);
        if (anterior != null) {
            anterior.invalidate(); // evita reutilizar una sesión previa
        }
        request.getSession(true).setAttribute(LoginConfig.SESION_USUARIO, usuario.getNombre());
        return "redirect:/matriculas";
    }

    @PostMapping("/logout")
    public String cerrarSesion(HttpSession sesion) {
        sesion.invalidate();
        return "redirect:/login?salio";
    }
}
