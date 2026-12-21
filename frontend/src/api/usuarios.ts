// Contratos de usuários, papéis e atribuições (RBAC, issue #48). Só o administrador usa.
import { requisitar } from "./cliente.ts";

export const PAPEIS = [
  "administrador",
  "organizador",
  "atleta",
  "administrador_de_locais",
] as const;
export type Papel = (typeof PAPEIS)[number];

export interface Usuario {
  id: number;
  email: string;
  nome: string | null;
  ativo: boolean;
  papeis: Papel[];
  /** Jogos que o usuário organiza. */
  jogos: number[];
  /** Locais que o usuário administra. */
  locais: number[];
}

export interface JogoParaAtribuir {
  id: number;
  data: string;
  local: string;
  ativo: boolean;
}

export interface LocalParaAtribuir {
  id: number;
  nome: string;
  ativo: boolean;
}

export interface Catalogo {
  jogos: JogoParaAtribuir[];
  locais: LocalParaAtribuir[];
}

export const CHAVE_USUARIOS = ["usuarios"] as const;
export const CHAVE_CATALOGO = ["usuarios", "catalogo"] as const;

export function listarUsuarios(): Promise<Usuario[]> {
  return requisitar<Usuario[]>("GET", "/api/usuarios");
}

export function buscarCatalogo(): Promise<Catalogo> {
  return requisitar<Catalogo>("GET", "/api/usuarios/catalogo");
}

export function cadastrarUsuario(pedido: {
  email: string;
  nome: string;
  papeis: Papel[];
}): Promise<Usuario> {
  return requisitar<Usuario>("POST", "/api/usuarios", pedido);
}

export function definirUsuarioAtivo(id: number, ativo: boolean): Promise<Usuario> {
  return requisitar<Usuario>("PUT", `/api/usuarios/${String(id)}/ativo`, { ativo });
}

export function atribuirPapel(id: number, papel: Papel): Promise<Usuario> {
  return requisitar<Usuario>("PUT", `/api/usuarios/${String(id)}/papeis/${papel}`, {});
}

export function retirarPapel(id: number, papel: Papel): Promise<Usuario> {
  return requisitar<Usuario>("DELETE", `/api/usuarios/${String(id)}/papeis/${papel}`);
}

export function atribuirJogo(id: number, jogoId: number): Promise<Usuario> {
  return requisitar<Usuario>("PUT", `/api/usuarios/${String(id)}/jogos/${String(jogoId)}`, {});
}

export function retirarJogo(id: number, jogoId: number): Promise<Usuario> {
  return requisitar<Usuario>("DELETE", `/api/usuarios/${String(id)}/jogos/${String(jogoId)}`);
}

export function atribuirLocal(id: number, localId: number): Promise<Usuario> {
  return requisitar<Usuario>("PUT", `/api/usuarios/${String(id)}/locais/${String(localId)}`, {});
}

export function retirarLocal(id: number, localId: number): Promise<Usuario> {
  return requisitar<Usuario>("DELETE", `/api/usuarios/${String(id)}/locais/${String(localId)}`);
}

export function definirJogoAtivo(id: number, ativo: boolean): Promise<void> {
  return requisitar<undefined>("PUT", `/api/jogos/${String(id)}/ativo`, { ativo });
}

export function definirLocalAtivo(id: number, ativo: boolean): Promise<void> {
  return requisitar<undefined>("PUT", `/api/locais/${String(id)}/ativo`, { ativo });
}
