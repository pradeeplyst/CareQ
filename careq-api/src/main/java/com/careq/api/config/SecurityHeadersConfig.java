package com.careq.api.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.HandlerInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.lang.NonNull;

@Configuration
public class SecurityHeadersConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(@NonNull InterceptorRegistry registry) {
        registry.addInterceptor(new SecurityHeaderInterceptor());
    }

    public static class SecurityHeaderInterceptor implements HandlerInterceptor {
        @Override
        public boolean preHandle(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
                @NonNull Object handler) {
            // Allow all permissions for Zoom
            response.setHeader("Permissions-Policy",
                    "camera=*, microphone=*, fullscreen=*, display-capture=*, geolocation=*, payment=*, usb=*");

            // CSP header
            response.setHeader("Content-Security-Policy",
                    "frame-ancestors 'self' http://localhost:* https://localhost:* " +
                            "https://us05web.zoom.us https://zoom.us https://*.zoom.us; " +
                            "default-src 'self' https: http://localhost:*; " +
                            "script-src 'self' 'unsafe-inline' 'unsafe-eval' https: http://localhost:*; " +
                            "style-src 'self' 'unsafe-inline' https:; " +
                            "img-src 'self' data: https: http://localhost:* blob:; " +
                            "font-src 'self' data: https:; " +
                            "connect-src 'self' https: http://localhost:* wss: ws:; " +
                            "media-src 'self' https: http://localhost:* blob:; " +
                            "object-src 'none'; " +
                            "frame-src 'self' https: http://localhost:*;");

            response.setHeader("X-Frame-Options", "SAMEORIGIN");
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setHeader("X-XSS-Protection", "1; mode=block");

            return true;
        }
    }
}
