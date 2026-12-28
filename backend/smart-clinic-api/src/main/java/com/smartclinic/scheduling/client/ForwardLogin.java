package com.smartclinic.scheduling.client;

import com.smartclinic.common.web.RequestIdFilter;
import feign.RequestInterceptor;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/** The call carries the login of the user, so the other service applies the same clinic and role rules. */
class ForwardLogin {

    @Bean
    RequestInterceptor loginInterceptor() {
        return request -> {
            Jwt token = (Jwt) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
            request.header("Authorization", "Bearer " + token.getTokenValue());
            request.header(RequestIdFilter.HEADER, MDC.get(RequestIdFilter.KEY));
        };
    }
}
