package pe.utec.bnp.web.dto;

/** Request de POST /api/injection-demo (ver docs/01_API_CONTRACT.md). */
public record InjectionRequest(String scale, String titulo) {
}
