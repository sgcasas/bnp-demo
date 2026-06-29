package pe.utec.bnp.queries;

import org.springframework.stereotype.Component;
import pe.utec.bnp.web.dto.ParamDef;
import pe.utec.bnp.web.dto.QueryInfo;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Catálogo fijo de las 3 consultas del Hito 2 (C1/C2/C3). El SQL viene tal cual de
 * docs/03_QUERIES.md; lo único agregado son los placeholders {@code ?} para los params
 * de usuario. Es la fuente de verdad para /api/queries (B2) y para ejecutar en /api/run (B3).
 */
@Component
public class QueryCatalog {

    /**
     * Definición completa de una consulta. {@code sql} usa placeholders {@code ?} en el
     * orden de {@code params} (así se bindean con JdbcTemplate). {@code sqlMostrado()}
     * deriva la versión con {@code $1..$n} solo para mostrar en pantalla.
     */
    /** Un índice del demo: su nombre (para {@code indicesDefinidos}) y su DDL idempotente. */
    public record IndexDef(String name, String ddl) {
    }

    public record QueryDef(
            String id,
            String nombre,
            String descripcion,
            boolean esRango,
            String sql,
            List<ParamDef> params,
            List<IndexDef> indexes
    ) {
        public QueryInfo toInfo() {
            return new QueryInfo(id, nombre, descripcion, esRango, params);
        }

        /** Nombres de los índices de esta consulta, en orden (para la respuesta de /api/run). */
        public List<String> indexNames() {
            return indexes.stream().map(IndexDef::name).toList();
        }

        /** Reemplaza cada {@code ?} por {@code $1, $2, ...} en orden (solo para mostrar). */
        public String sqlMostrado() {
            StringBuilder sb = new StringBuilder(sql.length() + 8);
            int n = 0;
            for (int i = 0; i < sql.length(); i++) {
                char ch = sql.charAt(i);
                if (ch == '?') {
                    sb.append('$').append(++n);
                } else {
                    sb.append(ch);
                }
            }
            return sb.toString();
        }
    }

    private final Map<String, QueryDef> byId = new LinkedHashMap<>();

    public QueryCatalog() {
        register(new QueryDef(
                "C1",
                "Lectores con multas pendientes sobre el promedio",
                "Filtro de igualdad + agregación con subconsulta (HAVING SUM > AVG).",
                false,
                """
                SELECT u.id_usuario
                FROM Usuario u
                JOIN Lector   l ON l.id_usuario   = u.id_usuario
                JOIN Prestamo p ON p.id_usuario   = u.id_usuario
                JOIN Multa    m ON m.id_prestamo  = p.id_prestamo
                WHERE m.estado_pago = 'Pendiente'
                GROUP BY u.id_usuario
                HAVING SUM(m.monto) > (
                    SELECT AVG(monto) FROM Multa WHERE estado_pago = 'Pendiente'
                )""",
                List.of(),
                List.of(
                        new IndexDef("idx_multa_estado_pago",
                                "CREATE INDEX IF NOT EXISTS idx_multa_estado_pago ON Multa(estado_pago)"),
                        new IndexDef("idx_multa_prestamo",
                                "CREATE INDEX IF NOT EXISTS idx_multa_prestamo ON Multa(id_prestamo)"),
                        new IndexDef("idx_prestamo_usuario",
                                "CREATE INDEX IF NOT EXISTS idx_prestamo_usuario ON Prestamo(id_usuario)")
                )
        ));

        register(new QueryDef(
                "C2",
                "Reservas por tema desde una fecha (rango B-tree)",
                "Filtro de RANGO de fechas + agregación por área Dewey. Usa índice B-tree.",
                true,
                """
                SELECT split_part(c.nombre_categoria, ' ', 1) AS tema,
                       COUNT(*) AS num_reservas
                FROM Reserva   r
                JOIN Libro     li ON li.id_libro     = r.id_libro
                JOIN Categoria c  ON c.id_categoria  = li.id_categoria
                WHERE r.fecha_reserva >= ?
                GROUP BY tema
                ORDER BY num_reservas DESC""",
                List.of(new ParamDef("desde", "date", "2025-01-01", true)),
                List.of(
                        new IndexDef("idx_reserva_fecha",
                                "CREATE INDEX IF NOT EXISTS idx_reserva_fecha ON Reserva USING btree (fecha_reserva)"),
                        new IndexDef("idx_libro_categoria",
                                "CREATE INDEX IF NOT EXISTS idx_libro_categoria ON Libro(id_categoria)"),
                        new IndexDef("idx_reserva_libro",
                                "CREATE INDEX IF NOT EXISTS idx_reserva_libro ON Reserva(id_libro)")
                )
        ));

        register(new QueryDef(
                "C3",
                "Autores prolíficos sin libros perdidos",
                "Subconsulta NOT EXISTS con joins anidados.",
                false,
                """
                SELECT a.id_autor, a.nombre, COUNT(DISTINCT e.id_libro) AS num_libros
                FROM Autor a
                JOIN Escribe e ON e.id_autor = a.id_autor
                WHERE NOT EXISTS (
                    SELECT 1
                    FROM Escribe e2
                    JOIN Prestamo      p  ON p.id_libro    = e2.id_libro
                    JOIN Libro_Perdido lp ON lp.id_prestamo = p.id_prestamo
                    WHERE e2.id_autor = a.id_autor
                )
                GROUP BY a.id_autor, a.nombre
                HAVING COUNT(DISTINCT e.id_libro) >= ?
                ORDER BY num_libros DESC
                LIMIT 10""",
                List.of(new ParamDef("minObras", "int", 5, true)),
                List.of(
                        new IndexDef("idx_escribe_libro",
                                "CREATE INDEX IF NOT EXISTS idx_escribe_libro ON Escribe(id_libro)"),
                        new IndexDef("idx_prestamo_libro",
                                "CREATE INDEX IF NOT EXISTS idx_prestamo_libro ON Prestamo(id_libro)"),
                        new IndexDef("idx_libroperdido_prestamo",
                                "CREATE INDEX IF NOT EXISTS idx_libroperdido_prestamo ON Libro_Perdido(id_prestamo)")
                )
        ));
    }

    private void register(QueryDef def) {
        byId.put(def.id(), def);
    }

    /** Definición completa por id (para B3). @return null si no existe. */
    public QueryDef get(String id) {
        return byId.get(id);
    }

    /** Catálogo público, en orden C1, C2, C3 (para B2). */
    public List<QueryInfo> catalog() {
        return byId.values().stream().map(QueryDef::toInfo).toList();
    }

    /** Todas las definiciones completas (para B3/B5). */
    public java.util.Collection<QueryDef> all() {
        return byId.values();
    }

    /** Todos los índices del demo (DDL idempotente) para crearlos al arrancar. */
    public List<IndexDef> allIndexes() {
        return byId.values().stream().flatMap(q -> q.indexes().stream()).toList();
    }
}
