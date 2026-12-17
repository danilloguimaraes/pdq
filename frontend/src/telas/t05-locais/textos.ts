// Textos de T-05 Locais e T-05b Local, copiados de 05-ux.md (seção Textos) e dos protótipos t05-locais.html e
// t05b-local.html.
import type { CampoDeContatoDoLocal } from "../../api/locais.ts";

export const TEXTOS_LOCAIS = {
  titulo: "Locais",
  configuracoes: "Configurações",
  novoLocal: "Novo local",
  adicionar: "Adicionar",
  adicionando: "Adicionando…",
  colunaLocal: "Local",
  colunaJogos: "Jogos",
  acoes: "Ações",
  renomear: "Renomear",
  nomeDoLocal: "Nome do local",
  salvar: "Salvar",
  salvando: "Salvando…",
  cancelar: "Cancelar",
  excluir: "Excluir",
  excluindo: "Excluindo…",
  tituloExcluir: "Excluir local",
  confirmarExclusao: (nome: string) =>
    `Excluir o local ${nome}? Fotos, endereço, contatos e observações também são apagados.`,
  exclusaoBloqueada: "Local com jogos não pode ser excluído.",
  vazio: "Nenhum local cadastrado. Cadastre o local antes de abrir um jogo.",
  localAdicionado: "Local adicionado.",
  localRenomeado: "Local renomeado.",
  localExcluido: "Local excluído.",
  localRepetido: (nome: string) => `Já existe o local ${nome}.`,
  nomeVazio: "Informe o nome do local.",
  erroAoCarregar: "Não foi possível carregar os locais. Tente de novo.",
  falhaAoSalvar: "Não foi possível salvar. Tente de novo.",
  falhaAoExcluir: "Não foi possível excluir o local. Nada mudou.",
  tentarDeNovo: "Tentar de novo",
} as const;

export const TEXTOS_LOCAL = {
  carregando: "Carregando…",
  erroAoCarregar: "Não foi possível carregar o local. Tente de novo.",
  tentarDeNovo: "Tentar de novo",
  voltarParaLocais: "Voltar para Locais",
  jogosNoLocal: (n: number) =>
    n === 0
      ? "Nenhum jogo neste local"
      : n === 1
        ? "1 jogo neste local"
        : `${String(n)} jogos neste local`,
  editar: "Editar",
  salvar: "Salvar",
  salvando: "Salvando…",
  cancelar: "Cancelar",
  dadosDoLocal: "Dados do local",
  nome: "Nome",
  endereco: "Endereço",
  contatos: "Contatos",
  observacoes: "Observações",
  ajudaEndereco: 'Opcional. O link "Abrir no mapa" usa este texto.',
  ajudaContatos: "Todos opcionais. Campo vazio não aparece no perfil.",
  opcional: "Opcional.",
  semEndereco: "Endereço não informado.",
  semContatos: "Nenhum contato cadastrado.",
  semObservacoes: "Sem observações.",
  abrirNoMapa: "Abrir no mapa",
  abreEmNovaAba: " (abre em nova aba)",
  alteracoesSalvas: "Alterações salvas.",
  camposInvalidos: "Corrija os campos marcados. Nada foi salvo.",
  falhaAoSalvar: "Não foi possível salvar. Tente de novo.",
  textoLongo: (limite: number) => `Use no máximo ${String(limite)} caracteres.`,

  // Galeria
  fotos: "Fotos",
  fotosComTotal: (n: number) => `Fotos (${String(n)})`,
  semFotos: "Nenhuma foto do local.",
  adicionarFotos: "Adicionar fotos",
  miniaturas: "Miniaturas das fotos",
  fotosEscolhidas: "Fotos escolhidas",
  emDestaque: "Em destaque",
  fotoNDeTotal: (n: number, total: number) => `foto ${String(n)} de ${String(total)}`,
  remover: "Remover",
  removerFotoN: (n: number) => ` foto ${String(n)}`,
  campoFotos: "Fotos",
  ajudaFotos: "JPG, PNG ou WebP, até 5 MB cada. Pode escolher várias.",
  legendaDaFoto: (n: number) => `Legenda da foto ${String(n)}`,
  ajudaLegenda: (posicao: number, local: string) =>
    `Opcional. Vira o texto alternativo. Vazio: "Foto ${String(posicao)} de ${local}".`,
  enviarFotos: (n: number) => (n === 1 ? "Enviar 1 foto" : `Enviar ${String(n)} fotos`),
  enviarFotosSemArquivo: "Enviar fotos",
  enviandoFotos: (n: number) => (n === 1 ? "Enviando 1 foto…" : `Enviando ${String(n)} fotos…`),
  enviando: "Enviando…",
  fotosAdicionadas: (n: number) =>
    n === 1 ? "1 foto adicionada." : `${String(n)} fotos adicionadas.`,
  arquivoInvalido: (arquivo: string) => `${arquivo}: use uma imagem JPG, PNG ou WebP de até 5 MB.`,
  nenhumaFotoEnviada: "Nenhuma foto foi enviada. Tire o arquivo inválido e tente de novo.",
  fotosDemais: "Escolha no máximo 10 fotos por envio.",
  legendaLonga: "Use uma legenda de até 200 caracteres.",
  falhaAoEnviar: "Não foi possível enviar as fotos. Nenhuma foto foi adicionada.",
  tituloRemoverFoto: "Remover foto",
  confirmarRemoverFoto: (texto: string, local: string) =>
    `Remover a foto "${texto}" de ${local}? Esta ação não pode ser desfeita.`,
  removerFoto: "Remover foto",
  removendo: "Removendo…",
  fotoRemovida: "Foto removida.",
  falhaAoRemover: "Não foi possível remover a foto. Nada mudou.",
} as const;

export const ROTULOS_DE_CONTATO_DO_LOCAL: Record<CampoDeContatoDoLocal, string> = {
  telefone: "Telefone",
  whatsapp: "WhatsApp",
  email: "E-mail",
  site: "Site",
  instagram: "Instagram",
};

export const AJUDAS_DE_CONTATO_DO_LOCAL: Partial<Record<CampoDeContatoDoLocal, string>> = {
  instagram: "Usuário, com ou sem @, ou o endereço do perfil.",
};

export const CONTATO_DO_LOCAL_INVALIDO: Record<CampoDeContatoDoLocal, string> = {
  telefone: "Informe o telefone com DDD, como (11) 91234-5678.",
  whatsapp: "Informe o WhatsApp com DDD, como (11) 91234-5678.",
  email: "Informe um e-mail válido, como nome@exemplo.com.",
  site: "Informe um endereço válido, como https://site.com.br.",
  instagram:
    "Informe o usuário do Instagram (letras, números, ponto e sublinhado, até 30) ou o endereço do perfil.",
};

/** Contatos cujo link abre em nova aba (WhatsApp, site e Instagram). */
export const CONTATO_DO_LOCAL_EXTERNO: Record<CampoDeContatoDoLocal, boolean> = {
  telefone: false,
  whatsapp: true,
  email: false,
  site: true,
  instagram: true,
};

export const TIPO_DO_CAMPO_DE_CONTATO_DO_LOCAL: Record<
  CampoDeContatoDoLocal,
  "tel" | "email" | "url" | "text"
> = {
  telefone: "tel",
  whatsapp: "tel",
  email: "email",
  site: "url",
  instagram: "text",
};
