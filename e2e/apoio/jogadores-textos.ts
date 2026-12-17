// Textos de T-01, T-03 e T-04 usados pelos CTs do UC-02, copiados de 05-ux.md (seção Textos).
// Mudança de texto na UX muda este arquivo, não os CTs.

export const TEXTOS_ENTRADA = {
  usuario: "Usuário",
  senha: "Senha",
  entrar: "Entrar",
} as const;

export const TEXTOS_JOGADORES = {
  // Comum aos formulários
  camposInvalidos: "Corrija os campos marcados. Nada foi salvo.",

  // T-03
  novoJogador: "Novo jogador",
  busca: "Buscar por nome ou apelido",
  situacao: "Situação",
  situacaoTodos: "Todos",
  ativo: "Ativo",
  inativo: "Inativo",
  avulso: "Avulso",
  mensalista: "Mensalista",

  // T-04 rótulos
  nome: "Nome",
  tipo: "Tipo",
  posicaoPadrao: "Posição padrão",
  convidadoPor: "Convidado por",
  foto: "Foto",
  contatos: "Contatos",
  apelidos: "Apelidos",
  novoApelido: "Novo apelido",
  adicionar: "Adicionar",
  salvar: "Salvar",
  cancelar: "Cancelar",

  // T-04 mensagens
  nomeVazio: "Informe o nome.",
  convidanteIgual: "O jogador não pode ser convidante de si mesmo.",
  apelidoRepetido: "Esse apelido já existe para este jogador.",
  apelidoDeOutro: (apelido: string, outro: string) =>
    `"${apelido}" também é nome ou apelido de ${outro}. Na conferência da lista, esse texto vai aparecer como dúvida.`,
  mudancaDeTipo:
    "A mudança vale para as cobranças geradas daqui em diante. As já geradas não mudam.",
  nomeRepetido: (nome: string) => `Já existe um jogador chamado ${nome}. Cadastrar mesmo assim?`,
  cadastrar: "Cadastrar",
  excluirJogador: "Excluir jogador",
  excluir: "Excluir",
  confirmarExclusao: (nome: string) =>
    `Excluir ${nome}? Foto, contatos e benefício também são apagados. Esta ação não pode ser desfeita.`,
  exclusaoBloqueada: (nome: string) =>
    `${nome} tem presenças, cobranças ou convidados ligados e não pode ser excluído. Você pode inativá-lo.`,
  inativar: "Inativar",
  jogadorCadastrado: "Jogador cadastrado.",
  alteracoesSalvas: "Alterações salvas.",
  jogadorInativado: "Jogador inativado.",

  // T-04 foto
  adicionarFoto: "Adicionar foto",
  trocarFoto: "Trocar foto",
  removerFoto: "Remover foto",
  salvarFoto: "Salvar foto",
  novaFoto: "Nova foto",
  enviandoFoto: "Enviando foto…",
  fotoInvalida: "Use uma imagem JPG, PNG ou WebP de até 5 MB.",
  fotoAtualContinua: "A foto atual continua.",
  confirmarRemoverFoto: (nome: string) =>
    `Remover a foto de ${nome}? Esta ação não pode ser desfeita. No lugar dela aparecem as iniciais do nome.`,
  fotoSalva: "Foto salva.",
  fotoRemovida: "Foto removida.",
  falhaSalvarFoto: "Não foi possível salvar a foto. A foto anterior continua.",
  falhaRemoverFoto: "Não foi possível remover a foto. A foto continua.",

  // T-04 contatos
  telefone: "Telefone",
  email: "E-mail",
  whatsapp: "WhatsApp",
  instagram: "Instagram",
  linkedin: "LinkedIn",
  facebook: "Facebook",
  semContatos: "Nenhum contato cadastrado.",
  editarContatos: "Editar contatos",
  adicionarContatos: "Adicionar contatos",
  salvarContatos: "Salvar contatos",
  contatosSalvos: "Contatos salvos.",
  contatoInvalido: {
    telefone: "Informe o telefone com DDD, como (11) 91234-5678.",
    whatsapp: "Informe o WhatsApp com DDD, como (11) 91234-5678.",
    email: "Informe um e-mail válido, como nome@exemplo.com.",
    instagram:
      "Informe o usuário do Instagram (letras, números, ponto e sublinhado, até 30) ou o endereço do perfil.",
    linkedin: "Informe o endereço do perfil, como linkedin.com/in/usuario, ou só o usuário.",
    facebook: "Informe o endereço do perfil, como facebook.com/usuario, ou só o usuário.",
  },
} as const;
