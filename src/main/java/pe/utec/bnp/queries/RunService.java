package pe.utec.bnp.queries;

import org.springframework.stereotype.Service;
import pe.utec.bnp.db.ScaleDataSources;
import pe.utec.bnp.queries.QueryCatalog.QueryDef;
import pe.utec.bnp.web.dto.InjectionRequest;
import pe.utec.bnp.web.dto.InjectionResponse;
import pe.utec.bnp.web.dto.ParamDef;
import pe.utec.bnp.web.dto.RunRequest;
import pe.utec.bnp.web.dto.RunResponse;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ejecuta una consulta del catálogo sobre una escala, con o sin índice, y devuelve filas,
 * tiempo y plan. El SQL SIEMPRE va por PreparedStatement (placeholders bindeados).
 *
 * <p>El toggle con/sin índice y el EXPLAIN ocurren en la MISMA conexión física: todo se hace
 * dentro de un único {@link org.springframework.jdbc.core.JdbcTemplate#execute(
 * org.springframework.jdbc.core.ConnectionCallback)}. "sin índice" = SET enable_* OFF en esa
 * conexión antes del EXPLAIN; al final se hace RESET (ver docs/03_QUERIES.md).
 */
@Service
public class RunService {

    private static final int MAX_ROWS = 50;

    private static final Pattern EXEC_TIME =
            Pattern.compile("Execution Time:\\s*([0-9.]+)\\s*ms");
    private static final Pattern PLAN_TIME =
            Pattern.compile("Planning Time:\\s*([0-9.]+)\\s*ms");

    private final ScaleDataSources scales;
    private final QueryCatalog catalog;

    public RunService(ScaleDataSources scales, QueryCatalog catalog) {
        this.scales = scales;
        this.catalog = catalog;
    }

    /** Un parámetro resuelto: el valor tipado que se bindea y el valor que se muestra. */
    private record Bound(Object bindValue, Object displayValue) {
    }

    /** Resultado crudo de la ejecución en la conexión. */
    private record Exec(String plan, double execMs, double planMs, long rowCount,
                        List<Map<String, Object>> rows) {
    }

    public RunResponse run(RunRequest req) {
        if (req == null || req.queryId() == null) {
            throw new IllegalArgumentException("Falta 'queryId'.");
        }
        QueryDef def = catalog.get(req.queryId());
        if (def == null) {
            throw new IllegalArgumentException("queryId desconocido: " + req.queryId());
        }
        String scale = validateScale(req.scale());

        List<Bound> bound = resolveParams(def, req.params());
        Exec exec = execute(scale, def.sql(), bound, req.withIndex());

        List<Object> display = bound.stream().map(Bound::displayValue).toList();
        return new RunResponse(
                def.id(),
                scale,
                req.withIndex(),
                def.sqlMostrado(),
                display,
                exec.execMs(),
                exec.planMs(),
                exec.rowCount(),
                exec.rows(),
                exec.plan(),
                def.indexNames()
        );
    }

    private String validateScale(String scale) {
        if (scale == null || !scales.hasScale(scale)) {
            throw new IllegalArgumentException("scale desconocida: " + scale);
        }
        if (!scales.isAlive(scale)) {
            throw new IllegalArgumentException("scale no cargada / sin conexión: " + scale);
        }
        return scale;
    }

    /**
     * Demo de prepared statements (B4): busca libros por título con la entrada CRUDA del usuario,
     * bindeada como un único parámetro {@code ?}. El comodín {@code %} envuelve el VALOR literal,
     * nunca el string SQL; por eso un payload de inyección entra como dato, no como código.
     */
    public InjectionResponse injectionDemo(InjectionRequest req) {
        String scale = validateScale(req != null ? req.scale() : null);
        String titulo = (req.titulo() != null) ? req.titulo() : "";

        String sql = "SELECT id_libro, titulo, disponibilidad FROM Libro WHERE titulo ILIKE ? LIMIT 50";
        String paramBindeado = "%" + titulo + "%";

        List<Map<String, Object>> rows = scales.jdbc(scale).query(sql, (rs, i) -> {
            ResultSetMetaData md = rs.getMetaData();
            Map<String, Object> row = new LinkedHashMap<>();
            for (int c = 1; c <= md.getColumnCount(); c++) {
                row.put(md.getColumnLabel(c), rs.getObject(c));
            }
            return row;
        }, paramBindeado);

        return new InjectionResponse(
                "SELECT id_libro, titulo, disponibilidad FROM Libro WHERE titulo ILIKE $1 LIMIT 50",
                paramBindeado,
                rows.size(),
                rows,
                "La entrada se bindeó como literal. No se ejecutó como SQL; las tablas siguen intactas."
        );
    }

    /** Resuelve los params declarados, en orden, tomando el valor del request o el default. */
    private List<Bound> resolveParams(QueryDef def, Map<String, Object> params) {
        List<Bound> out = new ArrayList<>();
        for (ParamDef p : def.params()) {
            Object raw = (params != null) ? params.get(p.name()) : null;
            if (raw == null || (raw instanceof String s && s.isBlank())) {
                raw = p.valorDefault();
            }
            if (raw == null) {
                throw new IllegalArgumentException("Falta el parámetro requerido: " + p.name());
            }
            out.add(convert(p, raw));
        }
        return out;
    }

    private Bound convert(ParamDef p, Object raw) {
        return switch (p.tipo()) {
            case "date" -> {
                LocalDate d = (raw instanceof LocalDate ld) ? ld : LocalDate.parse(String.valueOf(raw).trim());
                yield new Bound(d, d.toString());
            }
            case "int" -> {
                int v = (raw instanceof Number n) ? n.intValue() : Integer.parseInt(String.valueOf(raw).trim());
                yield new Bound(v, v);
            }
            default -> new Bound(raw, raw); // texto u otros: literal
        };
    }

    private Exec execute(String scale, String sql, List<Bound> bound, boolean withIndex) {
        return scales.jdbc(scale).execute((Connection conn) -> {
            try {
                if (!withIndex) {
                    setIndexScans(conn, false);
                }
                // Calentamiento: una corrida para estabilizar caché/plan (docs/03_QUERIES.md).
                runQueryRows(conn, sql, bound, /*collect*/ false);

                Exec data = runQueryRows(conn, sql, bound, /*collect*/ true);
                String plan = explainPlan(conn, sql, bound);
                return new Exec(plan, parseTime(plan, EXEC_TIME), parseTime(plan, PLAN_TIME),
                        data.rowCount(), data.rows());
            } catch (SQLException e) {
                throw new RuntimeException("Error ejecutando la consulta: " + e.getMessage(), e);
            } finally {
                try {
                    if (!withIndex) {
                        setIndexScans(conn, true); // RESET siempre
                    }
                } catch (SQLException ignore) {
                    // la conexión se cierra igual al salir del callback (sin pool)
                }
            }
        });
    }

    /** withIndex=false → SET enable_* OFF; true → RESET. En la conexión recibida. */
    private void setIndexScans(Connection conn, boolean reset) throws SQLException {
        String[] stmts = reset
                ? new String[]{"RESET enable_indexscan", "RESET enable_indexonlyscan", "RESET enable_bitmapscan"}
                : new String[]{"SET enable_indexscan = OFF", "SET enable_indexonlyscan = OFF", "SET enable_bitmapscan = OFF"};
        try (Statement st = conn.createStatement()) {
            for (String s : stmts) {
                st.execute(s);
            }
        }
    }

    /** Ejecuta el SELECT bindeado; si collect, junta hasta MAX_ROWS filas y cuenta el total. */
    private Exec runQueryRows(Connection conn, String sql, List<Bound> bound, boolean collect)
            throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, bound);
            try (ResultSet rs = ps.executeQuery()) {
                List<Map<String, Object>> rows = new ArrayList<>();
                long total = 0;
                ResultSetMetaData md = rs.getMetaData();
                int cols = md.getColumnCount();
                while (rs.next()) {
                    total++;
                    if (collect && rows.size() < MAX_ROWS) {
                        Map<String, Object> row = new LinkedHashMap<>();
                        for (int c = 1; c <= cols; c++) {
                            row.put(md.getColumnLabel(c), rs.getObject(c));
                        }
                        rows.add(row);
                    }
                }
                return new Exec(null, 0, 0, total, rows);
            }
        }
    }

    /** EXPLAIN (ANALYZE, FORMAT TEXT) bindeado; cada fila del ResultSet es una línea del plan. */
    private String explainPlan(Connection conn, String sql, List<Bound> bound) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("EXPLAIN (ANALYZE, FORMAT TEXT) " + sql)) {
            bind(ps, bound);
            try (ResultSet rs = ps.executeQuery()) {
                StringBuilder sb = new StringBuilder();
                while (rs.next()) {
                    if (sb.length() > 0) {
                        sb.append('\n');
                    }
                    sb.append(rs.getString(1));
                }
                return sb.toString();
            }
        }
    }

    private void bind(PreparedStatement ps, List<Bound> bound) throws SQLException {
        for (int i = 0; i < bound.size(); i++) {
            ps.setObject(i + 1, bound.get(i).bindValue());
        }
    }

    private double parseTime(String plan, Pattern pattern) {
        Matcher m = pattern.matcher(plan);
        return m.find() ? Double.parseDouble(m.group(1)) : 0.0;
    }
}
