// Contratos do cadastro de locais (07: CT-API-12, CT-API-45 a CT-API-49).
import { requisitar } from "./cliente.ts";
import type { Contato } from "./jogadores.ts";

export interface LocalNaLista {
  id: number;
  nome: string;
  jogos: number;
  fotos: number;
}

export interface ContatosDoLocal {
  telefone: Contato | null;
  whatsapp: Contato | null;
  email: Contato | null;
  site: Contato | null;
  instagram: Contato | null;
}

export type CampoDeContatoDoLocal = keyof ContatosDoLocal;

export const CAMPOS_DE_CONTATO_DO_LOCAL: readonly CampoDeContatoDoLocal[] = [
  "telefone",
  "whatsapp",
  "email",
  "site",
  "instagram",
];

export interface FotoDoLocal {
  id: number;
  posicao: number;
  legenda: string | null;
  textoAlternativo: string;
  url: string;
  miniaturaUrl: string;
  largura: number;
  altura: number;
}

export interface Local {
  id: number;
  nome: string;
  jogos: number;
  endereco: string | null;
  linkMapa: string | null;
  contatos: ContatosDoLocal;
  observacoes: string | null;
  fotos: FotoDoLocal[];
}

/** Perfil como digitado (CT-API-46). Vazio = ausente. */
export interface PerfilDoLocal {
  nome: string;
  endereco: string;
  contatos: Record<CampoDeContatoDoLocal, string>;
  observacoes: string;
}

export const CHAVE_LOCAIS = ["locais"] as const;

export function chaveDoLocal(id: number) {
  return ["local", id] as const;
}

export function listarLocais(): Promise<LocalNaLista[]> {
  return requisitar<LocalNaLista[]>("GET", "/api/locais");
}

export function cadastrarLocal(nome: string): Promise<LocalNaLista> {
  return requisitar<LocalNaLista>("POST", "/api/locais", { nome });
}

export function renomearLocal(id: number, nome: string): Promise<LocalNaLista> {
  return requisitar<LocalNaLista>("PUT", `/api/locais/${String(id)}`, { nome });
}

export function excluirLocal(id: number): Promise<void> {
  return requisitar("DELETE", `/api/locais/${String(id)}`);
}

export function verLocal(id: number): Promise<Local> {
  return requisitar<Local>("GET", `/api/locais/${String(id)}`);
}

export function alterarPerfil(id: number, perfil: PerfilDoLocal): Promise<Local> {
  return requisitar<Local>("PUT", `/api/locais/${String(id)}/perfil`, perfil);
}

/** CT-API-47: partes "arquivos" e "legendas", na mesma ordem (legenda vazia = sem legenda). */
export function adicionarFotos(
  id: number,
  fotos: { arquivo: File; legenda: string }[],
): Promise<{ adicionadas: number; fotos: FotoDoLocal[] }> {
  const corpo = new FormData();
  for (const { arquivo, legenda } of fotos) {
    corpo.append("arquivos", arquivo);
    corpo.append("legendas", legenda);
  }
  return requisitar("POST", `/api/locais/${String(id)}/fotos`, corpo);
}

export function removerFotoDoLocal(id: number, fotoId: number): Promise<void> {
  return requisitar("DELETE", `/api/locais/${String(id)}/fotos/${String(fotoId)}`);
}
