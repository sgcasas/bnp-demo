package pe.utec.bnp.web.dto;

import java.util.Map;

/** Request de POST /api/run (ver docs/01_API_CONTRACT.md). */
public record RunRequest(
        String queryId,
        String scale,
        boolean withIndex,
        Map<String, Object> params
) {
}
