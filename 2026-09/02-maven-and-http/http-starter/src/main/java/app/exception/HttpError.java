package app.exception;

public class HttpError extends RuntimeException {

    private final int code;

    public HttpError(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    public static HttpError bad(String message) {
        return new HttpError(400, message);
    }
}