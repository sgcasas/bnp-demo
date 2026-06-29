package pe.utec.bnp.web.dto;

import java.util.List;

/** Respuesta de GET /api/health (ver docs/01_API_CONTRACT.md). */
public record HealthResponse(
        String status,
        String defaultScale,
        List<String> scalesAvailable
) {
}
