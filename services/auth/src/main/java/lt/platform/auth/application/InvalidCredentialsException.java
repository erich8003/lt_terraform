package lt.platform.auth.application;

/** Mismo error para correo inexistente y clave incorrecta: no revela qué cuentas existen. */
public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
        super("Credenciales inválidas");
    }
}
