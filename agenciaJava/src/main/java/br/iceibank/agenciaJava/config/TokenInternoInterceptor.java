package br.iceibank.agenciaJava.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Component
public class TokenInternoInterceptor implements HandlerInterceptor {

    public static final String CABECALHO = "x-token-interno";

    private final byte[] tokenEsperado;

    public TokenInternoInterceptor(AgenciaConfig config) {
        this.tokenEsperado = config.getTokenInterno().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String recebido = request.getHeader(CABECALHO);
        if (recebido != null && MessageDigest.isEqual(tokenEsperado, recebido.getBytes(StandardCharsets.UTF_8))) {
            return true;
        }
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"erro\":\"Token interno ausente ou inválido.\"}");
        return false;
    }
}
