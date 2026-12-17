package br.pdq.acesso.dominio;

/** Usuário do sistema (04, Usuário). A senha só existe como hash Argon2id (RNF-01). */
public record Usuario(long id, String login, String hashSenha, boolean ativo) {}
