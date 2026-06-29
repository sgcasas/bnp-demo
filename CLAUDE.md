# CLAUDE.md — Backend BNP (IntelliJ)

Eres la instancia de Claude Code a cargo **solo del backend**. No edites nada del frontend.

## Antes de empezar (cada sesión)
Lee, en este orden: `docs/05_ESTADO.md` → `docs/02_HITOS.md` → `docs/01_API_CONTRACT.md` →
`docs/03_QUERIES.md` → `docs/04_DB_SETUP.md`. Esos archivos son la fuente de verdad.

## Tu objetivo
Un backend **simple** que ejecute las consultas reales del proyecto BNP y exponga la API de
`docs/01_API_CONTRACT.md`. El protagonista es el SQL, no el backend. Cero sobre-ingeniería.

## Stack (no cambiar sin avisar al humano)
- Java 21, Spring Boot 3.3+ (4.x está bien si ya lo usas).
- Dependencias: `spring-boot-starter-web`, `spring-boot-starter-jdbc`, driver `org.postgresql:postgresql`.
- **JDBC plano con `JdbcTemplate`. NADA de JPA/Hibernate ni entidades.** Las queries son SQL crudo.
- Maven o Gradle, lo que prefieras; deja documentado el comando de arranque.

## Estructura sugerida (mínima)
```
backend/
  src/main/java/.../bnp/
    BnpDemoApplication.java
    config/CorsConfig.java
    db/ScaleDataSources.java     // mapa scale -> DataSource/Connection desde application.yml
    startup/IndexInitializer.java// crea los índices (IF NOT EXISTS) en cada escala al arrancar
    queries/QueryCatalog.java    // C1/C2/C3: nombre, descripción, params, SQL con ?
    web/DemoController.java       // los 5 endpoints
    web/dto/...                   // records de request/response del contrato
  src/main/resources/application.yml
```

## Reglas duras
1. **Prepared statements siempre.** Todo valor que venga del usuario va por `?` (JdbcTemplate
   con args), jamás concatenado en el string SQL. Esto es lo que el profesor evalúa.
2. **El toggle con/sin índice va en la MISMA conexión** que el `EXPLAIN (ANALYZE)`. Usa
   `jdbcTemplate.execute(ConnectionCallback)` para hacer `SET ...` + EXPLAIN + `RESET ...`
   sobre la misma `Connection`. Ver `docs/03_QUERIES.md`.
3. Los índices se crean al arrancar con `CREATE INDEX IF NOT EXISTS` en cada escala. No los
   borres en runtime.
4. `/api/run` devuelve máx. 50 filas pero el `rowCount` real (cuenta total).
5. Respeta **exactamente** los nombres de campos JSON del contrato (el frontend depende de ellos).
   Si crees que un campo debe cambiar, escríbelo en `docs/05_ESTADO.md` y **no** lo cambies aún.
6. CORS: permití `http://localhost:5173` y orígenes que terminen en `.ngrok-free.app` y
   `.ngrok.app`. Para la demo puedes usar una config permisiva (`allowedOriginPatterns("*")`).

## Cómo parsear el tiempo
`EXPLAIN (ANALYZE, FORMAT TEXT) <query>` → busca las líneas `Execution Time:` y
`Planning Time:` en el resultado (cada fila del ResultSet es una línea del plan). Devuelve el
texto completo del plan en `plan`.

## Al terminar un hito
- Verifica que compila y arranca (`/api/health` responde).
- Marca el checkbox en `docs/02_HITOS.md` y agrega una línea al LOG de `docs/05_ESTADO.md`.

## Comando de arranque (documéntalo cuando lo definas)
`./mvnw spring-boot:run`  (o `./gradlew bootRun`) → http://localhost:8080
