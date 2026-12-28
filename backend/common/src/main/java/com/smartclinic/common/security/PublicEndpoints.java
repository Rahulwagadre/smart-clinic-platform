package com.smartclinic.common.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpMethod;
import java.util.List;

/** The requests of one service that need no login. */
public record PublicEndpoints(List<String> get, List<String> post) {

    boolean contains(HttpServletRequest request) {
        return HttpMethod.GET.matches(request.getMethod()) && get.contains(request.getRequestURI())
                || HttpMethod.POST.matches(request.getMethod()) && post.contains(request.getRequestURI());
    }
}
