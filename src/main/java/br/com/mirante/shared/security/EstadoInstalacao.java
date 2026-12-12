package br.com.mirante.shared.security;

/** Diz se a instalação já tem o primeiro usuário (antes disso, toda tela leva ao primeiro acesso). */
public interface EstadoInstalacao {

    boolean configurada();
}
