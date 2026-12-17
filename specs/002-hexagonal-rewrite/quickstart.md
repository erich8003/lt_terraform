# Guía de validación: reescritura hexagonal

1. `mvn -B -ntp -f services/pom.xml test` — todas las pruebas pasan (las 31 existentes más las nuevas de dominio y casos de uso).
2. Dominio puro: `grep -rE "import (org\.springframework|jakarta\.persistence|com\.fasterxml)" services/*/src/main/java/lt/platform/*/domain` no devuelve nada.
3. `scripts/build-images.ps1` y `scripts/up.ps1` — los 12 pods quedan `Ready`.
4. Flujo de punta a punta por `https://localhost:8443`: registro → login → producto (admin) → orden → pago → notificación; mismos códigos y cuerpos que antes (ver `docs/endpoints.md`).
