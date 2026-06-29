package pe.utec.bnp.web.dto;

import java.util.List;

/** Respuesta de GET /api/queries. */
public record QueriesResponse(List<QueryInfo> queries) {
}
