package pe.utec.bnp.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.utec.bnp.config.BnpProperties;
import pe.utec.bnp.db.ScaleDataSources;
import pe.utec.bnp.queries.QueryCatalog;
import pe.utec.bnp.queries.RunService;
import pe.utec.bnp.web.dto.HealthResponse;
import pe.utec.bnp.web.dto.InjectionRequest;
import pe.utec.bnp.web.dto.InjectionResponse;
import pe.utec.bnp.web.dto.QueriesResponse;
import pe.utec.bnp.web.dto.RunRequest;
import pe.utec.bnp.web.dto.RunResponse;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class DemoController {

    private final BnpProperties props;
    private final ScaleDataSources scales;
    private final QueryCatalog catalog;
    private final RunService runService;

    public DemoController(BnpProperties props, ScaleDataSources scales, QueryCatalog catalog,
                          RunService runService) {
        this.props = props;
        this.scales = scales;
        this.catalog = catalog;
        this.runService = runService;
    }

    /** Sanity check: devuelve qué escalas respondieron al ping (SELECT 1). */
    @GetMapping("/health")
    public HealthResponse health() {
        List<String> available = scales.declaredScales().stream()
                .filter(scales::isAlive)
                .toList();
        return new HealthResponse("ok", props.getDefaultScale(), available);
    }

    /** Catálogo fijo de consultas (C1/C2/C3) para que el frontend arme el selector. */
    @GetMapping("/queries")
    public QueriesResponse queries() {
        return new QueriesResponse(catalog.catalog());
    }

    /** Núcleo del demo: ejecuta una consulta con/sin índice y devuelve filas, tiempo y plan. */
    @PostMapping("/run")
    public RunResponse run(@RequestBody RunRequest req) {
        return runService.run(req);
    }

    /** Demo anti-SQL-injection: busca por título con la entrada cruda bindeada como un único ?. */
    @PostMapping("/injection-demo")
    public InjectionResponse injectionDemo(@RequestBody InjectionRequest req) {
        return runService.injectionDemo(req);
    }

    /** Requests inválidos (queryId/scale desconocidos, param faltante) → 400 { "error": ... }. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
    }

    /** Fallas de ejecución (BD caída, SQL) → 500 { "error": ... }. */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, String>> serverError(RuntimeException e) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", e.getMessage()));
    }
}
