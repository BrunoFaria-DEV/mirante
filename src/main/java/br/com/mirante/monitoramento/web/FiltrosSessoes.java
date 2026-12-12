package br.com.mirante.monitoramento.web;

import br.com.mirante.monitoramento.domain.StatusSessao;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;

public record FiltrosSessoes(
        UUID frente,
        UUID fonte,
        StatusSessao status,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,

        @Size(max = 500, message = "Use até 500 caracteres.")
        String q,

        Boolean incluirArquivadas) {}
