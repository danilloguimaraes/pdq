// Textos de T-11 Valores e dias de jogo, copiados de 05-ux.md (seção Textos e UC-07) e do protótipo
// t11-valores.html.
import type { TipoDeValor } from "../../api/configuracoes.ts";
import type { NomeDoDia } from "../../api/jogos.ts";

export const TEXTOS_VALORES = {
  titulo: "Valores e dias de jogo",
  mensalidade: "Mensalidade",
  avulso: "Avulso",
  diasDeJogo: "Dias de jogo",
  novaVigencia: "Nova vigência",
  formNova: (quadro: string) => `${quadro} · nova vigência`,
  formEditar: (quadro: string, data: string) => `${quadro} · editar vigência de ${data}`,
  colunaVigenteDesde: "Vigente desde",
  colunaValor: "Valor",
  colunaVencimento: "Vencimento",
  colunaDias: "Dias da semana",
  colunaEtiquetas: "Situação",
  acoes: "Ações",
  diaDoVencimento: (dia: number) => `dia ${String(dia)}`,
  vigenteDesde: "Vigente desde",
  valor: "Valor",
  ajudaValor: "Aceita vírgula ou ponto.",
  diaVencimento: "Dia de vencimento",
  grupoDias: "Dias de jogo",
  salvar: "Salvar",
  salvando: "Salvando…",
  cancelar: "Cancelar",
  editar: "Editar",
  excluir: "Excluir",
  excluindo: "Excluindo…",
  vigente: "Vigente",
  emUso: "Em uso",
  dicaEmUso: "Já usada em cobranças. Para mudar o valor, crie uma nova vigência.",
  vigenciaRepetida: (tipo: TipoDeValor, data: string) => `Já existe ${tipo} vigente desde ${data}.`,
  diasRepetidos: (data: string) => `Já existem dias de jogo vigentes desde ${data}.`,
  tituloExcluirValor: "Excluir vigência",
  tituloExcluirDias: "Excluir dias de jogo",
  excluirMensalidade: (valor: string, data: string) =>
    `Excluir a mensalidade de ${valor} vigente desde ${data}?`,
  excluirAvulso: (valor: string, data: string) =>
    `Excluir o valor de avulso de ${valor} vigente desde ${data}?`,
  excluirDias: (data: string, dias: string) =>
    `Excluir os dias de jogo vigentes desde ${data} (${dias})? As datas a partir de ${data} ` +
    "passam a seguir a configuração anterior, se houver. Valores e cobranças não mudam.",
  notaEdicaoDias: (data: string) =>
    "Vale na hora: muda o número de partidas das mensalidades e a indicação de partida avulsa " +
    `dos jogos a partir de ${data}. Valores e cobranças não mudam.`,
  valorInvalido: "Informe um valor maior que zero, com no máximo dois centavos.",
  diaInvalido: "Informe um dia entre 1 e 31.",
  dataVazia: "Informe a data.",
  nenhumDiaMarcado: "Marque pelo menos um dia da semana.",
  dia29a31: "Em meses sem esse dia, o vencimento fica no último dia do mês.",
  semMensalidade: "Nenhuma mensalidade cadastrada.",
  semAvulso: "Nenhum valor de avulso cadastrado.",
  semDiasDeJogo:
    "Nenhum dia de jogo configurado. Sem ele, todo jogo aparece como partida avulsa e as " +
    "mensalidades contam só os jogos já abertos.",
  vigenciaSalva: "Vigência salva.",
  diasSalvos: "Dias de jogo salvos.",
  diasExcluidos: "Dias de jogo excluídos.",
  erroAoCarregar: "Não foi possível carregar. Tente de novo.",
  tentarDeNovo: "Tentar de novo",
  falhaAoSalvar: "Não foi possível salvar. Tente de novo.",
  falhaAoExcluir: "Não foi possível excluir. Nada mudou.",
} as const;

/** Dias da semana na ordem de segunda a domingo, com o nome por extenso ("T-11 dias da semana"). */
export const DIAS_DA_SEMANA: readonly { nome: NomeDoDia; extenso: string }[] = [
  { nome: "segunda", extenso: "segunda-feira" },
  { nome: "terca", extenso: "terça-feira" },
  { nome: "quarta", extenso: "quarta-feira" },
  { nome: "quinta", extenso: "quinta-feira" },
  { nome: "sexta", extenso: "sexta-feira" },
  { nome: "sabado", extenso: "sábado" },
  { nome: "domingo", extenso: "domingo" },
];

/** "terça-feira e quinta-feira"; com três ou mais, "segunda-feira, quarta-feira e sexta-feira". */
export function diasPorExtenso(dias: readonly NomeDoDia[]): string {
  const nomes = DIAS_DA_SEMANA.filter((dia) => dias.includes(dia.nome)).map((dia) => dia.extenso);
  if (nomes.length <= 1) {
    return nomes.join("");
  }
  return `${nomes.slice(0, -1).join(", ")} e ${nomes[nomes.length - 1] ?? ""}`;
}
