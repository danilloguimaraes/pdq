// Textos de T-04 Jogador, copiados de 05-ux.md (seção Textos) e do protótipo t04-jogador.html.
import type {
  CampoDeContato,
  OrigemDoApelido,
  Posicao,
  TipoDeJogador,
} from "../../api/jogadores.ts";

export const TEXTOS_JOGADOR = {
  novoJogador: "Novo jogador",
  jogadores: "Jogadores",
  carregando: "Carregando…",
  naoEncontrado: "Jogador não encontrado.",
  erroAoCarregar: "Não foi possível carregar o jogador. Tente de novo.",
  presencas: "Presenças e faltas",
  cobrancas: "Cobranças",

  // Dados
  dados: "Dados",
  nome: "Nome",
  tipo: "Tipo",
  avulso: "Avulso",
  mensalista: "Mensalista",
  posicaoPadrao: "Posição padrão",
  naoInformada: "Não informada",
  linha: "Linha",
  goleiro: "Goleiro",
  ajudaPosicao: "Só sugestão. Quem decide a cobrança é a seção da lista.",
  convidadoPor: "Convidado por",
  ajudaConvidanteCadastro: "Opcional.",
  ajudaConvidanteEdicao: "Opcional. Busque entre os jogadores.",
  buscarJogador: "Buscar jogador",
  origemDoJogador: "Origem",
  ajudaOrigem: "De onde o jogador veio, por exemplo Appito.",
  origemNaFicha: (origem: string) => `Origem: ${origem}`,
  origemLonga: "Use no máximo 100 caracteres.",
  salvar: "Salvar",
  salvando: "Salvando…",
  cancelar: "Cancelar",
  voltar: "Voltar",
  ativo: "Ativo",
  inativo: "Inativo",

  // Mensagens
  camposInvalidos: "Corrija os campos marcados. Nada foi salvo.",
  falhaAoSalvar: "Não foi possível salvar. Tente de novo.",
  nomeVazio: "Informe o nome.",
  convidanteIgual: "O jogador não pode ser convidante de si mesmo.",
  convidanteInexistente: "Escolha um jogador da busca.",
  apelidoRepetido: "Esse apelido já existe para este jogador.",
  apelidoDeOutro: (apelido: string, outro: string) =>
    `"${apelido}" também é nome ou apelido de ${outro}. Na conferência da lista, esse texto vai aparecer como dúvida.`,
  mudancaDeTipo:
    "A mudança vale para as cobranças geradas daqui em diante. As já geradas não mudam.",
  tituloNomeRepetido: "Nome repetido",
  nomeRepetido: (nome: string) => `Já existe um jogador chamado ${nome}. Cadastrar mesmo assim?`,
  nomeRepetidoEdicao: (nome: string) => `Já existe um jogador chamado ${nome}. Salvar mesmo assim?`,
  cadastrar: "Cadastrar",
  jogadorCadastrado: "Jogador cadastrado.",
  alteracoesSalvas: "Alterações salvas.",

  // Situação e exclusão
  situacao: "Situação",
  situacaoAtivo:
    "Jogador ativo. Inativo não recebe mensalidade, mas continua sendo reconhecido nas listas e nos extratos.",
  situacaoInativo:
    "Jogador inativo. Não recebe mensalidade, mas continua sendo reconhecido nas listas e nos extratos.",
  inativar: "Inativar",
  reativar: "Reativar",
  jogadorInativado: "Jogador inativado.",
  jogadorReativado: "Jogador reativado.",
  excluirJogador: "Excluir jogador",
  excluir: "Excluir",
  confirmarExclusao: (nome: string) =>
    `Excluir ${nome}? Foto, contatos e benefício também são apagados. Esta ação não pode ser desfeita.`,
  naoEPossivelExcluir: "Não é possível excluir",
  exclusaoBloqueada: (nome: string) =>
    `${nome} tem presenças, cobranças ou convidados ligados e não pode ser excluído. Você pode inativá-lo.`,

  // Apelidos
  apelidos: "Apelidos",
  apelido: "Apelido",
  origem: "Origem",
  acoes: "Ações",
  nenhumApelido: "Nenhum apelido.",
  novoApelido: "Novo apelido",
  adicionar: "Adicionar",
  remover: "Remover",

  // Foto
  foto: "Foto",
  ajudaFotoCadastro: "Opcional. JPG, PNG ou WebP, até 5 MB.",
  ajudaFotoCadastroErro: "Opcional. Tire ou troque o arquivo para salvar o jogador.",
  adicionarFoto: "Adicionar foto",
  trocarFoto: "Trocar foto",
  removerFoto: "Remover foto",
  salvarFoto: "Salvar foto",
  novaFoto: "Nova foto",
  ajudaFoto: "JPG, PNG ou WebP, até 5 MB.",
  notaFoto: "A foto aparece recortada em círculo no perfil e na lista de jogadores.",
  enviandoFoto: "Enviando foto…",
  fotoInvalida: "Use uma imagem JPG, PNG ou WebP de até 5 MB.",
  fotoAtualContinua: "A foto atual continua.",
  confirmarRemoverFoto: (nome: string) =>
    `Remover a foto de ${nome}? Esta ação não pode ser desfeita. No lugar dela aparecem as iniciais do nome.`,
  removendo: "Removendo…",
  fotoSalva: "Foto salva.",
  fotoRemovida: "Foto removida.",
  falhaSalvarFoto: "Não foi possível salvar a foto. A foto anterior continua.",
  falhaRemoverFoto: "Não foi possível remover a foto. A foto continua.",

  // Contatos
  contatos: "Contatos",
  todosOpcionais: "Todos opcionais.",
  notaContatos: "Todos os campos são opcionais. Campo vazio não aparece no perfil.",
  semContatos: "Nenhum contato cadastrado.",
  editarContatos: "Editar contatos",
  adicionarContatos: "Adicionar contatos",
  salvarContatos: "Salvar contatos",
  contatosSalvos: "Contatos salvos.",
  abreEmNovaAba: " (abre em nova aba)",
} as const;

export const ROTULOS_DE_CONTATO: Record<CampoDeContato, string> = {
  telefone: "Telefone",
  email: "E-mail",
  whatsapp: "WhatsApp",
  instagram: "Instagram",
  linkedin: "LinkedIn",
  facebook: "Facebook",
};

export const AJUDAS_DE_CONTATO: Partial<Record<CampoDeContato, string>> = {
  telefone: "Com DDD, como (11) 91234-5678.",
  whatsapp: "Número com DDD. Pode ser o mesmo do telefone.",
  instagram: "Usuário, com ou sem @, ou o endereço do perfil.",
  linkedin: "Endereço do perfil, como linkedin.com/in/usuario.",
  facebook: "Endereço do perfil ou usuário.",
};

export const CONTATO_INVALIDO: Record<CampoDeContato, string> = {
  telefone: "Informe o telefone com DDD, como (11) 91234-5678.",
  whatsapp: "Informe o WhatsApp com DDD, como (11) 91234-5678.",
  email: "Informe um e-mail válido, como nome@exemplo.com.",
  instagram:
    "Informe o usuário do Instagram (letras, números, ponto e sublinhado, até 30) ou o endereço do perfil.",
  linkedin: "Informe o endereço do perfil, como linkedin.com/in/usuario, ou só o usuário.",
  facebook: "Informe o endereço do perfil, como facebook.com/usuario, ou só o usuário.",
};

/** Contatos cujo link abre em nova aba (perfis e WhatsApp). */
export const CONTATO_EXTERNO: Record<CampoDeContato, boolean> = {
  telefone: false,
  email: false,
  whatsapp: true,
  instagram: true,
  linkedin: true,
  facebook: true,
};

export function textoDoTipo(tipo: TipoDeJogador): string {
  return tipo === "mensalista" ? TEXTOS_JOGADOR.mensalista : TEXTOS_JOGADOR.avulso;
}

export function textoDaPosicao(posicao: Posicao | null): string {
  if (posicao === "goleiro") return TEXTOS_JOGADOR.goleiro;
  if (posicao === "linha") return TEXTOS_JOGADOR.linha;
  return TEXTOS_JOGADOR.naoInformada;
}

const ORIGENS: Record<OrigemDoApelido, string> = {
  lista: "lista",
  extrato: "extrato",
  migracao: "migração",
  cadastro: "cadastro",
};

export function textoDaOrigem(origem: OrigemDoApelido): string {
  return ORIGENS[origem];
}

/** Tipo do campo nativo de cada contato. */
export const TIPO_DO_CAMPO_DE_CONTATO: Record<CampoDeContato, "tel" | "email" | "text"> = {
  telefone: "tel",
  email: "email",
  whatsapp: "tel",
  instagram: "text",
  linkedin: "text",
  facebook: "text",
};
