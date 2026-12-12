package br.com.mirante.shared.erro;

import java.sql.SQLException;
import org.springframework.dao.DataIntegrityViolationException;

/** Utilitários para classificar exceções de banco. */
public final class Erros {

    private static final String FK_VIOLADA = "23503";

    private Erros() {}

    /** Verdadeiro quando a exclusão falhou porque o registro ainda é referenciado (SQLSTATE 23503). */
    public static boolean registroEmUso(DataIntegrityViolationException e) {
        Throwable t = e;
        while (t != null) {
            if (t instanceof SQLException sql && FK_VIOLADA.equals(sql.getSQLState())) {
                return true;
            }
            t = t.getCause();
        }
        return false;
    }
}
