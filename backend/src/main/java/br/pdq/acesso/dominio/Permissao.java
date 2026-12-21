package br.pdq.acesso.dominio;

/** Permissão exigida por uma função do sistema. Cada rota {@code /api} exige uma delas (RBAC, issue #48). */
public enum Permissao {
    /** Cadastrar usuários, ativar e desativar, atribuir e retirar papéis e atribuições. */
    USUARIOS_GERIR,
    JOGOS_ATIVAR,
    LOCAIS_ATIVAR,
    JOGADORES_CONSULTAR,
    JOGADORES_GERIR,
    JOGOS_CONSULTAR,
    /** Abrir jogos e administrar os jogos atribuídos ao usuário. */
    JOGOS_GERIR,
    /** Estruturar e confirmar a lista dos jogos atribuídos ao usuário. */
    LISTA_GERIR,
    LOCAIS_CONSULTAR,
    /** Cadastrar, renomear e excluir locais. */
    LOCAIS_GERIR,
    /** Manter os dados públicos de um local: do próprio local, ou de qualquer um com {@link #LOCAIS_GERIR}. */
    LOCAL_PERFIL_EDITAR,
    COBRANCAS_CONSULTAR,
    COBRANCAS_GERIR,
    EXTRATOS_GERIR,
    PENDENCIAS_GERIR,
    CONFIGURACOES_GERIR,
    JOGOS_PARTICIPAR
}
