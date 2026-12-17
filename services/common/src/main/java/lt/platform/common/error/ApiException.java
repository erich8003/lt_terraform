package lt.platform.common.error;

import org.springframework.http.HttpStatus;

/** Error de negocio con código HTTP; se responde como {"message": "..."}. */
public class ApiException extends RuntimeException {
    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
