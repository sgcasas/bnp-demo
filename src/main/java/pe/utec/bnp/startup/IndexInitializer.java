package pe.utec.bnp.startup;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import pe.utec.bnp.db.ScaleDataSources;
import pe.utec.bnp.queries.QueryCatalog;
import pe.utec.bnp.queries.QueryCatalog.IndexDef;

/**
 * Al arrancar, crea (idempotente, CREATE INDEX IF NOT EXISTS) todos los índices del demo
 * en cada escala que esté viva. No borra nada en runtime: el toggle "sin índice" se simula
 * con SET enable_* en la conexión (ver RunService), no removiendo índices.
 */
@Component
public class IndexInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(IndexInitializer.class);

    private final ScaleDataSources scales;
    private final QueryCatalog catalog;

    public IndexInitializer(ScaleDataSources scales, QueryCatalog catalog) {
        this.scales = scales;
        this.catalog = catalog;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (String scale : scales.declaredScales()) {
            if (!scales.isAlive(scale)) {
                log.info("[indices] escala '{}' no disponible; se omite la creación de índices", scale);
                continue;
            }
            var jdbc = scales.jdbc(scale);
            int ok = 0;
            for (IndexDef idx : catalog.allIndexes()) {
                try {
                    jdbc.execute(idx.ddl());
                    ok++;
                } catch (Exception e) {
                    log.warn("[indices] escala '{}': falló '{}': {}", scale, idx.name(), e.getMessage());
                }
            }
            log.info("[indices] escala '{}': {}/{} índices asegurados", scale, ok, catalog.allIndexes().size());
        }
    }
}
