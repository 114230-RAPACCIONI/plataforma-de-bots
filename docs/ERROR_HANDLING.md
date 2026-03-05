# Manejo de errores – Plataforma de Bots

## Contrato estándar de error

Toda la plataforma utiliza un formato común de respuesta de error en JSON:

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Invalid request",
  "timestamp": "2026-03-04T12:00:00.000Z",
  "path": "/api/..."
}
```

- **code**: Código de error (ej. `VALIDATION_ERROR`, `BAD_REQUEST`, `UNAUTHORIZED`, `FORBIDDEN`, `CONFLICT`, `INTERNAL_ERROR`).
- **message**: Mensaje legible para el cliente.
- **timestamp**: ISO-8601 del momento del error.
- **path**: Ruta del request que generó el error (opcional, puede ser vacío).

Para compatibilidad con clientes existentes, los servicios incluyen también el campo **error** (normalmente el mismo valor que `code`). Se recomienda usar **code** para lógica (p. ej. redirigir a login si `code === 'UNAUTHORIZED'`) y **message** para mostrar al usuario.

## Handlers por servicio

| Servicio | MethodArgumentNotValidException | IllegalArgumentException | IllegalStateException | SecurityException | Exception |
|----------|--------------------------------|---------------------------|------------------------|------------------|-----------|
| identity-service | Sí | Sí | Sí | Sí | Sí |
| audit-service | Sí | Sí | Sí | Sí | Sí |
| bot-catalog, api-key, notification, bot-runtime, webhook, etc. | Sí (o equivalente) | Sí | Sí | Sí | Sí |

## Códigos de error habituales

- `VALIDATION_ERROR` – Fallo de validación (@Valid, DTO).
- `BAD_REQUEST` – Argumento inválido (IllegalArgumentException).
- `UNAUTHORIZED` – No autenticado o token/key inválida.
- `FORBIDDEN` – Sin permiso (SecurityException).
- `CONFLICT` – Estado inválido (IllegalStateException).
- `INTERNAL_ERROR` – Error no controlado (500).

## Uso en el frontend

El dashboard puede mostrar `message` al usuario y usar `code` para lógica (por ejemplo, redirigir a login solo en `UNAUTHORIZED`). El campo `error` se mantiene para compatibilidad con código que ya lo consumía.
