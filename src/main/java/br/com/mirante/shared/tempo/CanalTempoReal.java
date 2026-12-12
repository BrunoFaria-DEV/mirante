package br.com.mirante.shared.tempo;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
public class CanalTempoReal {
    private final Map<String, Set<SseEmitter>> topicos = new ConcurrentHashMap<>();

    public SseEmitter inscrever(String topico) {
        var emissor = new SseEmitter(0L);
        Runnable remover = () -> remover(topico, emissor);
        emissor.onCompletion(remover);
        emissor.onTimeout(remover);
        emissor.onError(erro -> remover.run());
        topicos.compute(topico, (chave, inscritos) -> {
            var grupo = inscritos == null ? ConcurrentHashMap.<SseEmitter>newKeySet() : inscritos;
            grupo.add(emissor);
            return grupo;
        });
        enviar(topico, emissor, SseEmitter.event().comment("conectado"));
        return emissor;
    }

    public void publicar(String topico, String evento, Object dados) {
        topicos.getOrDefault(topico, Set.of())
                .forEach(emissor ->
                        enviar(topico, emissor, SseEmitter.event().name(evento).data(dados)));
    }

    @Scheduled(fixedDelay = 20_000)
    void heartbeat() {
        topicos.forEach((topico, inscritos) -> inscritos.forEach(
                emissor -> enviar(topico, emissor, SseEmitter.event().comment("heartbeat"))));
    }

    private void enviar(String topico, SseEmitter emissor, SseEmitter.SseEventBuilder evento) {
        try {
            emissor.send(evento);
        } catch (IOException | IllegalStateException e) {
            remover(topico, emissor);
        }
    }

    private void remover(String topico, SseEmitter emissor) {
        topicos.computeIfPresent(topico, (chave, inscritos) -> {
            inscritos.remove(emissor);
            return inscritos.isEmpty() ? null : inscritos;
        });
    }
}
