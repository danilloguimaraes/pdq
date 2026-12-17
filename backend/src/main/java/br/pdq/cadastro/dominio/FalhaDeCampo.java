package br.pdq.cadastro.dominio;

/** Campo de formulário recusado por uma regra do cadastro, com o código da tabela de contratos de 07. */
public record FalhaDeCampo(String campo, String codigo) {}
