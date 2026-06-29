package pe.utec.bnp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Configuración del demo bajo el prefijo {@code bnp} en application.yml:
 * la escala por defecto, el mapa scale -> jdbcUrl y las credenciales.
 */
@ConfigurationProperties(prefix = "bnp")
public class BnpProperties {

    private String defaultScale = "1k";
    /** scale ("1k","10k","100k","1M") -> jdbcUrl. LinkedHashMap conserva el orden del yml. */
    private Map<String, String> scales = new LinkedHashMap<>();
    private String dbUser = "postgres";
    private String dbPassword = "postgres";

    public String getDefaultScale() {
        return defaultScale;
    }

    public void setDefaultScale(String defaultScale) {
        this.defaultScale = defaultScale;
    }

    public Map<String, String> getScales() {
        return scales;
    }

    public void setScales(Map<String, String> scales) {
        this.scales = scales;
    }

    public String getDbUser() {
        return dbUser;
    }

    public void setDbUser(String dbUser) {
        this.dbUser = dbUser;
    }

    public String getDbPassword() {
        return dbPassword;
    }

    public void setDbPassword(String dbPassword) {
        this.dbPassword = dbPassword;
    }
}
