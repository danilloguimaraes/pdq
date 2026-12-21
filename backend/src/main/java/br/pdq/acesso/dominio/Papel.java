package br.pdq.acesso.dominio;

import static br.pdq.acesso.dominio.Permissao.*;

import java.util.EnumSet;
import java.util.Set;

/** Papéis iniciais e o conjunto de permissões de cada um. Um usuário tem um ou mais papéis. */
public enum Papel {
    ADMINISTRADOR(
            "administrador",
            EnumSet.of(
                    USUARIOS_GERIR,
                    JOGOS_ATIVAR,
                    LOCAIS_ATIVAR,
                    JOGADORES_CONSULTAR,
                    JOGOS_CONSULTAR,
                    LOCAIS_CONSULTAR)),
    ORGANIZADOR(
            "organizador",
            EnumSet.of(
                    JOGADORES_CONSULTAR,
                    JOGADORES_GERIR,
                    JOGOS_CONSULTAR,
                    JOGOS_GERIR,
                    LISTA_GERIR,
                    LOCAIS_CONSULTAR,
                    LOCAIS_GERIR,
                    LOCAL_PERFIL_EDITAR,
                    COBRANCAS_CONSULTAR,
                    COBRANCAS_GERIR,
                    EXTRATOS_GERIR,
                    PENDENCIAS_GERIR,
                    CONFIGURACOES_GERIR)),
    ATLETA("atleta", EnumSet.of(JOGOS_PARTICIPAR)),
    ADMINISTRADOR_DE_LOCAIS("administrador_de_locais", EnumSet.of(LOCAIS_CONSULTAR, LOCAL_PERFIL_EDITAR));

    private final String codigo;
    private final Set<Permissao> permissoes;

    Papel(String codigo, Set<Permissao> permissoes) {
        this.codigo = codigo;
        this.permissoes = Set.copyOf(permissoes);
    }

    /** Valor gravado no banco e usado na API. */
    public String codigo() {
        return codigo;
    }

    public Set<Permissao> permissoes() {
        return permissoes;
    }

    public static Papel de(String codigo) {
        for (Papel papel : values()) {
            if (papel.codigo.equals(codigo)) {
                return papel;
            }
        }
        throw new IllegalArgumentException("Papel desconhecido: " + codigo);
    }

    public static Set<Permissao> permissoesDe(Set<Papel> papeis) {
        Set<Permissao> todas = EnumSet.noneOf(Permissao.class);
        papeis.forEach(papel -> todas.addAll(papel.permissoes));
        return todas;
    }
}
