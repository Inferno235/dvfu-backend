package app.filter;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class CachedBodyRequest
        extends HttpServletRequestWrapper {

    private final byte[] body;

    public CachedBodyRequest(
            HttpServletRequest request,
            byte[] body
    ) {
        super(request);
        this.body = body;
    }


    @Override
    public ServletInputStream getInputStream() {

        ByteArrayInputStream input =
                new ByteArrayInputStream(body);

        return new ServletInputStream() {

            @Override
            public int read() {
                return input.read();
            }

            @Override
            public boolean isFinished() {
                return input.available() == 0;
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setReadListener(
                    ReadListener listener
            ) {
                throw new UnsupportedOperationException(
                        "Async reading is not supported"
                );
            }
        };
    }


    @Override
    public BufferedReader getReader() {

        return new BufferedReader(
                new InputStreamReader(
                        getInputStream(),
                        StandardCharsets.UTF_8
                )
        );
    }
}