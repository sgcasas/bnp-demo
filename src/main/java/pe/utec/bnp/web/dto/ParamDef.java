package pe.utec.bnp.web.dto;

/**
 * Declaración de un parámetro de usuario de una consulta (ver docs/01_API_CONTRACT.md).
 * {@code valorDefault} es Object porque varía por tipo: "2025-01-01" (date) o 5 (int);
 * se serializa como JSON {@code "default"} para respetar el nombre del contrato.
 */
public record ParamDef(
        String name,
        String tipo,
        @com.fasterxml.jackson.annotation.JsonProperty("default") Object valorDefault,
        boolean requerido
) {
}
