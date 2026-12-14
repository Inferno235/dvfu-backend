package app.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.Set;

@Component
public class QueryParameterFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String path = request.getServletPath();
        String method = request.getMethod();

        Set<String> allowed = allowedParameters(path, method);

        Map<String, String[]> parameters =
                request.getParameterMap();

        for (Map.Entry<String, String[]> entry
                : parameters.entrySet()) {

            if (!allowed.contains(entry.getKey())) {

                reject(response, "Unknown query parameter");
                return;
            }

            if (entry.getValue().length != 1) {

                reject(response, "Duplicate query parameter");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }


    private Set<String> allowedParameters(
            String path,
            String method
    ) {

        if (!method.equals("GET")) {
            return Set.of();
        }

        return switch (path) {

            case "/products" ->
                    Set.of("name", "inStock");

            case "/orders" ->
                    Set.of("type", "status", "productId");

            default -> Set.of();
        };
    }


    private void reject(
            HttpServletResponse response,
            String message
    ) throws IOException {

        response.setStatus(400);

        response.setContentType(
                "application/json; charset=utf-8"
        );

        response.getWriter().write(
                "{\"error\":\"" + message + "\"}"
        );
    }
}