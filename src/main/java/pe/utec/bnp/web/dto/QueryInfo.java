package pe.utec.bnp.web.dto;

import java.util.List;

/** Item público del catálogo de GET /api/queries (sin el SQL interno). */
public record QueryInfo(
        String id,
        String nombre,
        String descripcion,
        boolean esRango,
        List<ParamDef> params
) {
}
