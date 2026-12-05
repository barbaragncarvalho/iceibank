package br.iceibank.agenciaJava.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration
@EnableScheduling
public class ConcorrenciaConfig {

    @Bean(destroyMethod = "shutdown")
    public ExecutorService executorProtocolo() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    @Bean
    public ThreadPoolTaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler agendador = new ThreadPoolTaskScheduler();
        agendador.setPoolSize(2);
        agendador.setThreadNamePrefix("agencia-agendador-");
        return agendador;
    }
}
