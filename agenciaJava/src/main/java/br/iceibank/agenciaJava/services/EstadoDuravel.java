package br.iceibank.agenciaJava.services;

import br.iceibank.agenciaJava.config.AgenciaConfig;
import br.iceibank.agenciaJava.exception.NegocioException;
import br.iceibank.agenciaJava.model.ContaModel;
import br.iceibank.agenciaJava.model.CoordenacaoModel;
import br.iceibank.agenciaJava.model.ParticipacaoModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

@Component
public class EstadoDuravel {

    private static final Logger log = LoggerFactory.getLogger(EstadoDuravel.class);

    record Instantaneo(List<ContaModel> contas, List<CoordenacaoModel> coordenacoes,
                       List<ParticipacaoModel> participacoes) {
    }

    private final ReentrantLock trava = new ReentrantLock();
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final Path caminho;
    private final Path temporario;

    private Map<Integer, ContaModel> contas = new LinkedHashMap<>();
    private Map<String, CoordenacaoModel> coordenacoes = new LinkedHashMap<>();
    private Map<String, ParticipacaoModel> participacoes = new LinkedHashMap<>();

    @Autowired
    public EstadoDuravel(AgenciaConfig config) {
        this(config.getDiretorioDados(), config.getIdAgencia());
    }

    public EstadoDuravel(Path diretorio, int idAgencia) {
        try {
            Files.createDirectories(diretorio);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível criar a pasta de dados " + diretorio, e);
        }
        this.caminho = diretorio.resolve("estado-agencia-" + idAgencia + ".json");
        this.temporario = diretorio.resolve("estado-agencia-" + idAgencia + ".json.tmp");
        this.trava.lock();
        try {
            carregar();
        } finally {
            this.trava.unlock();
        }
    }

    public <T> T comTrava(Supplier<T> acao) {
        trava.lock();
        try {
            return acao.get();
        } catch (NegocioException e) {
            throw e; 
        } catch (RuntimeException e) {
            log.error("Falha durante operação sobre o estado; recarregando o último estado durável", e);
            carregar();
            throw e;
        } finally {
            trava.unlock();
        }
    }

    public void comTrava(Runnable acao) {
        comTrava(() -> {
            acao.run();
            return null;
        });
    }

    private void exigirTrava() {
        if (!trava.isHeldByCurrentThread()) {
            throw new IllegalStateException("O estado só pode ser acessado dentro de comTrava(...)");
        }
    }

    public Map<Integer, ContaModel> contas() {
        exigirTrava();
        return contas;
    }

    public Map<String, CoordenacaoModel> coordenacoes() {
        exigirTrava();
        return coordenacoes;
    }

    public Map<String, ParticipacaoModel> participacoes() {
        exigirTrava();
        return participacoes;
    }

    public Map<String, JsonNode> instantaneoDeTransacoes() {
        return comTrava(() -> {
            Map<String, JsonNode> visao = new LinkedHashMap<>();
            visao.put("coordenacoes", mapper.valueToTree(List.copyOf(coordenacoes.values())));
            visao.put("participacoes", mapper.valueToTree(List.copyOf(participacoes.values())));
            return visao;
        });
    }

    public void salvar() {
        exigirTrava();
        try {
            byte[] bytes = mapper.writeValueAsBytes(new Instantaneo(
                    List.copyOf(contas.values()),
                    List.copyOf(coordenacoes.values()),
                    List.copyOf(participacoes.values())));

            try (FileChannel canal = FileChannel.open(temporario, StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                while (buffer.hasRemaining()) {
                    canal.write(buffer);
                }
                canal.force(true);
            }
            moverAtomicamente();
        } catch (IOException | JacksonException e) {
            throw new IllegalStateException("Falha ao gravar o estado da agência em " + caminho, e);
        }
    }

    private void moverAtomicamente() throws IOException {
        try {
            Files.move(temporario, caminho, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporario, caminho, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void carregar() {
        contas = new LinkedHashMap<>();
        coordenacoes = new LinkedHashMap<>();
        participacoes = new LinkedHashMap<>();
        if (!Files.exists(caminho)) {
            return;
        }
        try {
            Instantaneo dados = mapper.readValue(Files.readAllBytes(caminho), Instantaneo.class);
            nuloComoVazio(dados.contas()).forEach(c -> contas.put(c.getId(), c));
            nuloComoVazio(dados.coordenacoes()).forEach(c -> coordenacoes.put(c.getTxId(), c));
            nuloComoVazio(dados.participacoes()).forEach(p -> participacoes.put(p.chave(), p));
        } catch (IOException | JacksonException e) {
            throw new IllegalStateException("Arquivo de estado ilegível ou corrompido: " + caminho, e);
        }
        log.info("Estado carregado de {}: {} contas, {} coordenações, {} participações",
                caminho, contas.size(), coordenacoes.size(), participacoes.size());
    }

    private static <T> List<T> nuloComoVazio(List<T> lista) {
        return lista == null ? List.of() : lista;
    }
}
