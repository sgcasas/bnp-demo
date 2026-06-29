package pe.utec.bnp.web.dto;

import java.util.List;
import java.util.Map;

/** Respuesta de POST /api/run (ver docs/01_API_CONTRACT.md). */
public record RunResponse(
        String queryId,
        String scale,
        boolean withIndex,
        String sqlMostrado,
        List<Object> paramsBindeados,
        double executionTimeMs,
        double planningTimeMs,
        long rowCount,
        List<Map<String, Object>> rows,
        String plan,
        List<String> indicesDefinidos
) {
}
