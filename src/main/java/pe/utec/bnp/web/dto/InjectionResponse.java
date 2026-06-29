package pe.utec.bnp.web.dto;

import java.util.List;
import java.util.Map;

/** Respuesta de POST /api/injection-demo (ver docs/01_API_CONTRACT.md). */
public record InjectionResponse(
        String sqlMostrado,
        String paramBindeado,
        long rowCount,
        List<Map<String, Object>> rows,
        String nota
) {
}
