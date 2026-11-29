package pe.uch.intro_spring_mvc.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Protege todas las pantallas: si no hay sesión iniciada, redirige a /login.
 * También deja disponible el nombre del usuario ("usuarioActual") para la barra superior.
 */
@Configuration
public class LoginConfig implements WebMvcConfigurer {

    public static final String SESION_USUARIO = "usuarioNombre";

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                    Object handler) throws Exception {
                if (request.getSession(false) != null
                        && request.getSession(false).getAttribute(SESION_USUARIO) != null) {
                    return true;
                }
                response.sendRedirect(request.getContextPath() + "/login");
                return false;
            }

            @Override
            public void postHandle(HttpServletRequest request, HttpServletResponse response,
                    Object handler, ModelAndView mav) {
                if (mav != null && request.getSession(false) != null) {
                    mav.addObject("usuarioActual",
                            request.getSession(false).getAttribute(SESION_USUARIO));
                }
            }
        }).excludePathPatterns("/login", "/css/**", "/img/**", "/error", "/favicon.ico");
    }
}
