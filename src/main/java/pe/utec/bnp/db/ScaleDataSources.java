package pe.utec.bnp.db;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Component;
import pe.utec.bnp.config.BnpProperties;

import javax.sql.DataSource;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Mantiene un {@link DataSource} por escala, construido desde {@link BnpProperties}.
 * Para el demo (pocos usuarios) usamos {@link DriverManagerDataSource}: abre una conexión
 * nueva por request, sin pool. Esto deja al toggle con/sin índice trabajando sobre la
 * misma conexión física dentro de cada operación (ver docs/03_QUERIES.md).
 */
@Component
public class ScaleDataSources {

    private final BnpProperties props;
    private final Map<String, DataSource> dataSources = new LinkedHashMap<>();

    public ScaleDataSources(BnpProperties props) {
        this.props = props;
        props.getScales().forEach((scale, jdbcUrl) -> {
            DriverManagerDataSource ds = new DriverManagerDataSource(jdbcUrl, props.getDbUser(), props.getDbPassword());
            ds.setDriverClassName("org.postgresql.Driver");
            dataSources.put(scale, ds);
        });
    }

    /** Escalas declaradas en config (no necesariamente todas vivas). */
    public Set<String> declaredScales() {
        return dataSources.keySet();
    }

    public boolean hasScale(String scale) {
        return dataSources.containsKey(scale);
    }

    /** @throws IllegalArgumentException si la escala no está declarada en config. */
    public DataSource dataSource(String scale) {
        DataSource ds = dataSources.get(scale);
        if (ds == null) {
            throw new IllegalArgumentException("Escala desconocida: " + scale);
        }
        return ds;
    }

    public JdbcTemplate jdbc(String scale) {
        return new JdbcTemplate(dataSource(scale));
    }

    /** true si la escala responde a un SELECT 1 (la BD existe y acepta conexión). */
    public boolean isAlive(String scale) {
        DataSource ds = dataSources.get(scale);
        if (ds == null) {
            return false;
        }
        try {
            Integer one = new JdbcTemplate(ds).queryForObject("SELECT 1", Integer.class);
            return one != null && one == 1;
        } catch (Exception e) {
            return false;
        }
    }
}
