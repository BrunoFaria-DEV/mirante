package br.com.mirante.monitoramento.web;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;

public record FiltrosHistorico(
        UUID frente,
        @Size(max = 30, message = "Use até 30 caracteres.") String tipo,

        @Size(max = 120, message = "Use até 120 caracteres.")
        String ferramenta,

        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,

        @Size(max = 1000, message = "Use até 1000 caracteres.")
        String q) {}
