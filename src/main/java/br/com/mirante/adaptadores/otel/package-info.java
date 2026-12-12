/**
 * Receptor OTLP reservado para a v2. O mapeamento planejado usa
 * {@code gen_ai.conversation.id} para a sessão e {@code gen_ai.agent.id} e
 * {@code gen_ai.agent.name} para o agente. Um span {@code execute_tool} com
 * {@code gen_ai.tool.name} gera FERRAMENTA_INICIO e FERRAMENTA_FIM nos extremos
 * do span. {@code gen_ai.usage.input_tokens} e {@code gen_ai.usage.output_tokens}
 * alimentam os contadores de tokens.
 */
package br.com.mirante.adaptadores.otel;
