# 05 — Estado del trabajo (BITÁCORA VIVA)

> Lee esto **primero** para saber dónde quedó todo. Cada instancia de Claude Code
> **agrega una entrada al cerrar un hito** y actualiza la tabla de abajo.
> No borres entradas viejas; solo agrega al final del log.

## Estado actual de los hitos

| Hito | Descripción                         | Estado      | Quién / cuándo |
|------|-------------------------------------|-------------|----------------|
| B1   | Esqueleto + /api/health             | ✅ hecho     | Claude(B) / 2026-06-28 |
| B2   | /api/queries                        | ✅ hecho     | Claude(B) / 2026-06-28 |
| B3   | /api/run (con/sin índice)           | ✅ hecho     | Claude(B) / 2026-06-28 |
| B4   | /api/injection-demo                 | ✅ hecho     | Claude(B) / 2026-06-28 |
| B5   | /api/benchmark (opcional)           | ⬜ pendiente |                |
| F1   | Esqueleto + healthcheck             | ⬜ pendiente |                |
| F2   | Selector de consulta                | ⬜ pendiente |                |
| F3   | Panel de ejecución                  | ⬜ pendiente |                |
| F4   | Panel de SQL injection              | ⬜ pendiente |                |
| F5   | Gráfico 1k→1M (opcional)            | ⬜ pendiente |                |
| D1   | Correr local                        | ⬜ pendiente |                |
| D2   | ngrok                               | ⬜ pendiente |                |
| D3   | Ensayo de demo                      | ⬜ pendiente |                |

Estados: ⬜ pendiente · 🟨 en curso · ✅ hecho · ⛔ bloqueado

## Cómo resumir el proyecto en una frase (para retomar rápido)
Demo web (React + Spring Boot/JDBC) que ejecuta las 3 consultas del Hito 2 BNP contra
PostgreSQL, alternando con/sin índice, mostrando tiempo y plan, con un panel anti-SQL-injection.
Contrato de API en `01_API_CONTRACT.md`.

## Decisiones / cambios de contrato (solo el humano aprueba)
- (vacío)

## Bloqueos / dudas para Casas
- (vacío)

---

## LOG (agregar al final, formato: fecha — [B/F] — hito — qué se hizo)

- 2026-06-28 — [docs] — setup — Creados los archivos fuente (docs + CLAUDE.md de backend y frontend).
- 2026-06-28 — [B] — B4 — `POST /api/injection-demo`. `RunService.injectionDemo` ejecuta `SELECT id_libro, titulo, disponibilidad FROM Libro WHERE titulo ILIKE ? LIMIT 50` con la entrada cruda bindeada en UN solo `?` (el `%` envuelve el VALOR literal: `"%"+titulo+"%"`, nunca el string SQL). Devuelve `sqlMostrado` (con `$1`), `paramBindeado`, `rowCount`, `rows` y `nota`. **Verificado en bnp_1k** con los 3 payloads del doc (`Historia' OR '1'='1`, `'; DROP TABLE Reserva; --`, `x%' UNION SELECT dni FROM Usuario --`): los 3 → 0 filas, `paramBindeado` muestra el payload completo como literal, y `reserva` siguió con 100 filas (el DROP no se ejecutó). Búsqueda normal (`Diario`) → 50 filas con id/titulo/disponibilidad.
- 2026-06-28 — [B] — B3 — `POST /api/run` implementado. `IndexInitializer` crea los 9 índices (IF NOT EXISTS) al arrancar en cada escala viva (9/9 ok en 1k y 1M). `RunService` ejecuta TODO con PreparedStatement bindeado; el toggle con/sin índice (`SET enable_indexscan/indexonlyscan/bitmapscan = OFF` + warmup + `EXPLAIN (ANALYZE, FORMAT TEXT)` + query de filas + `RESET` en `finally`) ocurre en la MISMA conexión vía `JdbcTemplate.execute(ConnectionCallback)`. Parsea `Execution Time`/`Planning Time`; rows máx 50 con `rowCount` total real; `sqlMostrado` con `$1..$n`, `paramsBindeados` tipados (date→"2025-..", int→5), `indicesDefinidos` por consulta. Errores → `{error}` (400 queryId/scale inválida o no cargada; 500 fallo de ejecución). **Verificado contra bnp_1k y bnp_1m**: C2 desde=2025-08-01 en 1M → CON índice `Bitmap Heap Scan` sobre `idx_reserva_fecha`, SIN índice `Seq Scan` (mecanismo demostrado); C1 (26 filas, sin params) y C3 (minObras=2, LIMIT 10) OK. NOTA: la verificación se corrió en :8081 porque había una instancia vieja en :8080; reiniciar la app de IntelliJ para exponer /api/run. Credenciales por env `BNP_DB_USER`/`BNP_DB_PASSWORD`.
- 2026-06-28 — [B] — B2 — `QueryCatalog` con C1/C2/C3 (SQL crudo del Hito 2 + placeholders `?`, en orden de bindeo; deriva `sqlMostrado` con `$1..$n` para B3). `GET /api/queries` devuelve el catálogo público exacto del contrato (id, nombre, descripcion, esRango, params con `default` tipado: `5` int en C3, `"2025-01-01"` date en C2). Verificado contra `localhost:8080/api/queries`.
- 2026-06-28 — [B] — B1 — Esqueleto Spring Boot 4.1 (Java 21, JDBC plano). Config `bnp.*` en application.yml (scales 1k/10k/100k/1M, user/pass por env). `ScaleDataSources` con un `DriverManagerDataSource` por escala. `GET /api/health` pinguea cada escala (SELECT 1) y devuelve las vivas. CORS para localhost:5173 y *.ngrok. Excluida `DataSourceAutoConfiguration`. Compila y arranca; `/api/health` → 200 `{"status":"ok","defaultScale":"1k","scalesAvailable":[]}` (vacío: aún no existen las BD `bnp_*`). Arranque: `./mvnw spring-boot:run`.
