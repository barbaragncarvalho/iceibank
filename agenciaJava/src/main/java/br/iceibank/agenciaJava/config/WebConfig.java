package br.iceibank.agenciaJava.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final JwtInterceptor jwtInterceptor;
    private final TokenInternoInterceptor tokenInternoInterceptor;

    public WebConfig(JwtInterceptor jwtInterceptor, TokenInternoInterceptor tokenInternoInterceptor) {
        this.jwtInterceptor = jwtInterceptor;
        this.tokenInternoInterceptor = tokenInternoInterceptor;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(false);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(jwtInterceptor)
                .addPathPatterns("/contas/**", "/transferencias")
                .excludePathPatterns("/auth/login", "/auth/registro", "/contas/*/creditar-remoto", "/bully/**");
        registry.addInterceptor(tokenInternoInterceptor)
                .addPathPatterns("/2pc/**", "/bully/eleicao", "/bully/coordenador");
    }
}