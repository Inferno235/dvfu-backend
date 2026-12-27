package app.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class RequestSizeFilter extends OncePerRequestFilter {

    private static final int MAX_BODY_SIZE = 65536;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        if (request.getContentLengthLong() > MAX_BODY_SIZE) {
            reject(response);
            return;
        }

        byte[] body = request.getInputStream()
                .readNBytes(MAX_BODY_SIZE + 1);

        if (body.length > MAX_BODY_SIZE) {
            reject(response);
            return;
        }

        CachedBodyRequest wrappedRequest =
                new CachedBodyRequest(request, body);

        filterChain.doFilter(wrappedRequest, response);
    }


    private void reject(HttpServletResponse response)
            throws IOException {

        response.setStatus(413);
        response.setContentType(
                "application/json; charset=utf-8"
        );

        response.getWriter().write(
                "{\"error\":\"Body too large\"}"
        );
    }
}