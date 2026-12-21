// Sessão do organizador (UC-01, ADR-07): consulta de GET /api/sessao e perda de sessão (401) em qualquer chamada.
import { useQuery, type QueryClient } from "@tanstack/react-query";
import { ErroDaApi, requisitar } from "../api/cliente.ts";

export interface Sessao {
  email: string;
  nome: string | null;
  /** Códigos dos papéis: administrador, organizador, atleta, administrador_de_locais. */
  papeis: string[];
  /** Permissões que os papéis dão (RBAC); a API confere de novo em cada chamada. */
  permissoes: string[];
  /** "Hoje" do relógio da aplicação, aaaa-mm-dd. A SPA usa este valor para datas sugeridas. */
  hoje: string;
  expiraPorInatividadeEm: string;
}

export const CHAVE_SESSAO = ["sessao"] as const;

/** Estado de navegação de T-01: veio de uma sessão expirada (UC-01 E2). */
export interface EstadoDaEntrada {
  expirou?: boolean;
}

export function buscarSessao(): Promise<Sessao> {
  return requisitar<Sessao>("GET", "/api/sessao");
}

/**
 * Sessão atual. Não refaz a consulta sozinha: o layout confere de novo a cada troca de tela, e a entrada já deixa a
 * sessão carregada antes de sair de T-01.
 */
export function useSessao() {
  return useQuery({
    queryKey: CHAVE_SESSAO,
    queryFn: buscarSessao,
    retry: false,
    staleTime: Infinity,
  });
}

/** Esconde da interface o que o usuário não pode usar. Quem de fato recusa é a API (403). */
export function usePermissao(permissao: string): boolean {
  const sessao = useSessao();
  return sessao.data?.permissoes.includes(permissao) ?? false;
}

/** Erro da API que significa "sem sessão": 401 sessao_ausente, sessao_expirada ou acesso_encerrado (07, Convenções). */
export function erroDeSessao(
  erro: unknown,
): "sessao_ausente" | "sessao_expirada" | "acesso_encerrado" | null {
  if (erro instanceof ErroDaApi && erro.problema.status === 401) {
    const codigo = erro.problema.codigo;
    if (
      codigo === "sessao_ausente" ||
      codigo === "sessao_expirada" ||
      codigo === "acesso_encerrado"
    ) {
      return codigo;
    }
  }
  return null;
}

/** Endereço de T-01 com o retorno para a tela atual (A2). */
export function enderecoDaEntrada(caminho: string): string {
  return `/entrar?retorno=${encodeURIComponent(caminho)}`;
}

/** Retorno aceito depois de entrar: só caminho interno da SPA; o resto vira T-02. */
export function destinoDepoisDeEntrar(retorno: string | null): string {
  if (
    retorno === null ||
    !retorno.startsWith("/") ||
    retorno.startsWith("//") ||
    retorno.startsWith("/entrar")
  ) {
    return "/";
  }
  return retorno;
}

interface Navegador {
  navigate(destino: string, opcoes: { replace: boolean; state: EstadoDaEntrada }): Promise<void>;
}

/**
 * Qualquer chamada com 401 de sessão leva a T-01 sem mostrar dado nenhum (RN-01, CA-04, E2). Os dados em cache são
 * descartados. Depois de entrar, o organizador volta à tela em que estava (A2).
 */
export function aoPerderSessao(
  erro: unknown,
  roteador: Navegador,
  clienteDeConsultas: QueryClient,
): void {
  const codigo = erroDeSessao(erro);
  if (codigo === null) {
    return;
  }
  const { pathname, search } = window.location;
  if (pathname === "/entrar") {
    return;
  }
  clienteDeConsultas.clear();
  void roteador.navigate(enderecoDaEntrada(pathname + search), {
    replace: true,
    state: { expirou: codigo === "sessao_expirada" || codigo === "acesso_encerrado" },
  });
}
