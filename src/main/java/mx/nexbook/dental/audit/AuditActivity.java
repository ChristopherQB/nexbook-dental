package mx.nexbook.dental.audit;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import mx.nexbook.dental.identity.ClinicUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class AuditActivity implements WebMvcConfigurer {
    private static final Logger LOG = LoggerFactory.getLogger(AuditActivity.class);
    private final JdbcClient db;

    AuditActivity(JdbcClient db) { this.db = db; }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                        Object handler, Exception failure) {
                record(request, response, failure);
            }
        }).addPathPatterns("/api/**");
    }

    private void record(HttpServletRequest request, HttpServletResponse response, Exception failure) {
        String method = request.getMethod();
        int status = response.getStatus();
        if (failure != null || status < 200 || status >= 300
                || !("POST".equals(method) || "PUT".equals(method) || "DELETE".equals(method) || "PATCH".equals(method))) return;
        if (!(request.getUserPrincipal() instanceof Authentication auth)
                || !(auth.getPrincipal() instanceof ClinicUser user)
                || !(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE) instanceof String route)) return;

        try {
            db.sql("insert into audit_event(clinic_id,actor_id,method,route,status) values (?,?,?,?,?)")
                    .params(user.clinicId(), user.accountId(), method, route, status).update();
        } catch (DataAccessException ex) {
            LOG.error("Audit event could not be stored: method={}, route={}, failure={}",
                    method, route, ex.getClass().getSimpleName());
        }
    }
}
