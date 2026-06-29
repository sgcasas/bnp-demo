package pe.utec.bnp.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * CORS para la demo: frontend local (Vite) y túneles de ngrok.
 * allowedOriginPatterns admite comodines; usamos "*" para no pelear con ngrok el día de la demo.
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns(
                        "http://localhost:5173",
                        "https://*.ngrok-free.app",
                        "https://*.ngrok.app",
                        "*")
                .allowedMethods("GET", "POST", "OPTIONS")
                .allowedHeaders("*");
    }
}
