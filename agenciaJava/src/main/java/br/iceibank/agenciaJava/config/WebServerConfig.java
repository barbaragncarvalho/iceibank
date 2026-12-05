package br.iceibank.agenciaJava.config;

import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.boot.web.server.servlet.ConfigurableServletWebServerFactory;
import org.springframework.stereotype.Component;

@Component
public class WebServerConfig implements WebServerFactoryCustomizer<ConfigurableServletWebServerFactory> {

    private final AgenciaConfig config;

    public WebServerConfig(AgenciaConfig config) {
        this.config = config;
    }

    @Override
    public void customize(ConfigurableServletWebServerFactory factory) {
        factory.setPort(config.getPorta());
    }
}
