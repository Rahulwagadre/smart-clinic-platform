package com.smartclinic.gateway;

import com.smartclinic.common.web.RequestIdFilter;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.uri;
import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;
import static org.springframework.cloud.gateway.server.mvc.predicate.GatewayRequestPredicates.path;

/** Decides which service answers a request. Paths outside /api, such as the public key, are not reachable. */
@Configuration
public class RouteConfig {

    @Bean
    RouterFunction<ServerResponse> routes(@Value("${app.services.notification}") String notificationUrl,
                                          @Value("${app.services.billing}") String billingUrl,
                                          @Value("${app.services.patient}") String patientUrl,
                                          @Value("${app.services.api}") String apiUrl) {
        // The first match wins.
        return forward("notification", notificationUrl, "/api/v1/notifications", "/api/v1/notifications/**")
                .and(forward("billing", billingUrl, "/api/v1/invoices", "/api/v1/invoices/**"))
                .and(forward("patient", patientUrl, "/api/v1/patients", "/api/v1/patients/**", "/api/v1/visits/**"))
                .and(forward("api", apiUrl, "/api/**"));
    }

    private static RouterFunction<ServerResponse> forward(String name, String url, String... paths) {
        return route(name)
                .route(path(paths), http())
                .before(uri(url))
                .before(RouteConfig::addRequestId)
                .build();
    }

    private static ServerRequest addRequestId(ServerRequest request) {
        return ServerRequest.from(request)
                .headers(headers -> headers.set(RequestIdFilter.HEADER, MDC.get(RequestIdFilter.KEY)))
                .build();
    }
}
