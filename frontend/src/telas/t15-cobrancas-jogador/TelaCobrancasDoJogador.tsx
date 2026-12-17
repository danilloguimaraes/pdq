// T-15 Cobranças do jogador (UC-11 A2, UC-17; protótipo t15-cobrancas-jogador.html). Todas as cobranças do jogador
// por CT-API-27, inclusive pagas, isentas e dispensadas, com pagamentos, dispensa, benefício aplicado e N da
// mensalidade calculado na hora (RN-81, RN-83, RN-84, CA-85). O cabeçalho e o benefício atual vêm de CT-API-05.
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Link, useParams } from "react-router";
import {
  buscarDoJogador,
  chaveDoJogador as chaveDasCobrancas,
  type CobrancaDoJogador,
  type PagamentoDaCobranca,
} from "../../api/cobrancas.ts";
import { chaveDoJogador, verJogador, type Jogador } from "../../api/jogadores.ts";
import { useSessao } from "../../app/sessao.ts";
import { dataCurta } from "../../util/datas.ts";
import { reais } from "../../util/dinheiro.ts";
import { porPartidas } from "../../util/partidas.ts";
import { ProvedorDeAcoesDaTela } from "../../componentes/ProvedorDeAcoesDaTela.tsx";
import { BotaoPagarEmDinheiro } from "../d01-pagamento/BotaoPagarEmDinheiro.tsx";
import { AcaoDispensar } from "../d02-dispensar/AcaoDispensar.tsx";
import { TEXTOS_PAGAMENTO } from "../d01-pagamento/textos.ts";
import { ExcluirPagamento } from "./ExcluirPagamento.tsx";
import { mesDaReferencia, textoDoJogo } from "../t13-cobrancas/referencia.ts";
import {
  TEXTOS_COBRANCAS as TC,
  TEXTOS_COBRANCAS_DO_JOGADOR as T,
} from "../t13-cobrancas/textos.ts";

type Filtro = keyof typeof T.situacoes;
type SituacaoNaTela = Exclude<Filtro, "todas">;

const CLASSE_DA_SITUACAO: Record<SituacaoNaTela, string> = {
  aberta: "etq aviso",
  paga: "etq sucesso",
  isenta: "etq info",
  dispensada: "etq",
};

/** A isenta é paga para o domínio, mas a tela mostra "Isenta" no lugar de "Paga" (INV-53). */
function situacaoNaTela(cobranca: CobrancaDoJogador): SituacaoNaTela {
  return cobranca.isenta && cobranca.situacao === "paga" ? "isenta" : cobranca.situacao;
}

/** "Mensalidade · 12/2026" ou "Avulso · qui, 10/12/2026 · Fair Play". */
function tituloDaCobranca(cobranca: CobrancaDoJogador): string {
  const { referencia } = cobranca;
  const detalhe =
    referencia.jogo === undefined ? mesDaReferencia(referencia) : textoDoJogo(referencia.jogo);
  return `${TC.tipos[cobranca.tipo]} · ${detalhe}`;
}

function TituloDoCartao({
  cobranca,
  hoje,
  jogador,
}: {
  cobranca: CobrancaDoJogador;
  hoje: string | null;
  jogador: string;
}) {
  const situacao = situacaoNaTela(cobranca);
  const vencida = situacao === "aberta" && hoje !== null && cobranca.vencimento < hoje;
  const { jogo } = cobranca.referencia;
  return (
    <h2>
      <span>
        {TC.tipos[cobranca.tipo]} ·{" "}
        {jogo === undefined ? (
          mesDaReferencia(cobranca.referencia)
        ) : (
          <Link to={`/jogos/${String(jogo.id)}`}>{textoDoJogo(jogo)}</Link>
        )}{" "}
        <span className={CLASSE_DA_SITUACAO[situacao]}>{T.situacoes[situacao]}</span>
        {vencida && (
          <>
            {" "}
            <span className="etq erro">{T.vencida}</span>
          </>
        )}
      </span>
      {situacao === "aberta" && (
        <span className="acoes">
          <BotaoPagarEmDinheiro cobranca={cobranca} jogador={jogador} />
          <AcaoDispensar cobranca={cobranca} jogador={jogador} />
        </span>
      )}
    </h2>
  );
}

/** Linha de destaque: "R$ 40,00 por 6 partidas" na mensalidade; "Isenta: R$ 0,00 … (cheio R$ …)" na isenta. */
function ValorEmDestaque({ cobranca }: { cobranca: CobrancaDoJogador }) {
  const mes = mesDaReferencia(cobranca.referencia);
  const porN =
    cobranca.partidas === null
      ? null
      : porPartidas(cobranca.valorCentavos, cobranca.partidas.n, mes);
  let texto: string | null = porN;
  if (cobranca.isenta) {
    texto = T.isenta(porN ?? reais(0), reais(cobranca.valorCheioCentavos));
  }
  if (texto === null) {
    return null;
  }
  return (
    <p className="por-partidas" style={{ marginBottom: "8px" }}>
      {texto}
    </p>
  );
}

function beneficioAplicado(cobranca: CobrancaDoJogador): string {
  const { beneficio } = cobranca;
  if (beneficio === null) {
    return T.semBeneficio;
  }
  const cheio = reais(cobranca.valorCheioCentavos);
  return beneficio.percentual === 100
    ? T.beneficioIsencao(cheio, beneficio.contribuicao)
    : T.beneficioComAbatimento(cheio, beneficio.percentual, beneficio.contribuicao);
}

function Dados({ cobranca }: { cobranca: CobrancaDoJogador }) {
  const situacao = situacaoNaTela(cobranca);
  return (
    <dl className="dados">
      <dt>{T.valor}</dt>
      <dd className="num">{reais(cobranca.valorCentavos)}</dd>
      <dt>{T.beneficioAplicado}</dt>
      <dd>{beneficioAplicado(cobranca)}</dd>
      {situacao !== "isenta" && (
        <>
          <dt>{T.pago}</dt>
          <dd className="num">{reais(cobranca.pagoCentavos)}</dd>
        </>
      )}
      {(situacao === "aberta" || situacao === "paga") && (
        <>
          <dt>{T.saldo}</dt>
          <dd className="num">{reais(cobranca.saldoCentavos)}</dd>
        </>
      )}
      <dt>{T.vencimento}</dt>
      <dd>{dataCurta(cobranca.vencimento)}</dd>
      {cobranca.dispensa !== null && (
        <>
          <dt>{T.dispensadaEm}</dt>
          <dd>{dataCurta(cobranca.dispensa.data)}</dd>
          <dt>{T.motivo}</dt>
          <dd>{cobranca.dispensa.motivo}</dd>
        </>
      )}
    </dl>
  );
}

function entradaDoPagamento(pagamento: PagamentoDaCobranca): string {
  if (pagamento.entrada === null) {
    return T.semEntrada;
  }
  const data = dataCurta(pagamento.entrada.data);
  return pagamento.entrada.pagador === null ? data : `${data} · ${pagamento.entrada.pagador}`;
}

function Pagamentos({ cobranca, titulo }: { cobranca: CobrancaDoJogador; titulo: string }) {
  if (cobranca.isenta && cobranca.pagamentos.length === 0) {
    return (
      <p className="fraco" style={{ margin: 0 }}>
        {T.semPagamentoIsenta(cobranca.beneficio?.contribuicao ?? "")}
      </p>
    );
  }
  if (cobranca.pagamentos.length === 0) {
    return <p className="fraco pequeno">{T.nenhumPagamento}</p>;
  }
  return (
    <table>
      <caption className="so-leitor">{T.pagamentosDe(titulo)}</caption>
      <thead>
        <tr>
          <th scope="col">{T.colunaData}</th>
          <th scope="col" className="valor">
            {T.colunaValor}
          </th>
          <th scope="col">{T.colunaForma}</th>
          <th scope="col">{T.colunaEntrada}</th>
          <th scope="col">{T.colunaObservacao}</th>
          <th scope="col">
            <span className="so-leitor">{TEXTOS_PAGAMENTO.colunaAcoes}</span>
          </th>
        </tr>
      </thead>
      <tbody>
        {cobranca.pagamentos.map((pagamento) => (
          <tr key={pagamento.id}>
            <td>{dataCurta(pagamento.data)}</td>
            <td className="valor">{reais(pagamento.valorCentavos)}</td>
            <td>{T.formas[pagamento.forma]}</td>
            <td>{entradaDoPagamento(pagamento)}</td>
            <td>{pagamento.observacao ?? ""}</td>
            <td className="valor">
              <ExcluirPagamento cobranca={cobranca} pagamento={pagamento} />
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}

function CartaoDaCobranca({
  cobranca,
  hoje,
  jogador,
}: {
  cobranca: CobrancaDoJogador;
  hoje: string | null;
  jogador: string;
}) {
  const titulo = tituloDaCobranca(cobranca);
  return (
    <section className="cartao" aria-label={titulo}>
      <TituloDoCartao cobranca={cobranca} hoje={hoje} jogador={jogador} />
      <ValorEmDestaque cobranca={cobranca} />
      <Dados cobranca={cobranca} />
      <Pagamentos cobranca={cobranca} titulo={titulo} />
    </section>
  );
}

function BeneficioAtual({ jogador }: { jogador: Jogador }) {
  const { beneficio } = jogador;
  if (beneficio === null) {
    return null;
  }
  const descricao = beneficio.isencao ? T.isencao : T.abatimentoDe(beneficio.percentual);
  return (
    <div className="msg info">
      <p style={{ marginBottom: "4px" }}>
        <strong>{T.beneficioAtual(descricao, beneficio.contribuicao)}</strong> ·{" "}
        <Link to={`/jogadores/${String(jogador.id)}`}>{T.verNoJogador}</Link>
      </p>
      <p>{T.notaBeneficio}</p>
    </div>
  );
}

function Erro({ aoTentar }: { aoTentar: () => void }) {
  return (
    <div className="msg erro" role="alert">
      <p>{T.erro}</p>
      <button className="btn sec peq" type="button" onClick={aoTentar}>
        {T.tentarDeNovo}
      </button>
    </div>
  );
}

function Carregando() {
  return (
    <div className="cartao" aria-busy="true">
      <span className="so-leitor">{T.carregando}</span>
      <span className="esqueleto" style={{ width: "30%", height: "28px" }}></span>
      <span className="esqueleto" style={{ width: "95%" }}></span>
    </div>
  );
}

export function TelaCobrancasDoJogador() {
  const { id = "" } = useParams();
  const jogadorId = Number(id);
  const sessao = useSessao();
  const [filtro, setFiltro] = useState<Filtro>("todas");
  const jogador = useQuery({
    queryKey: chaveDoJogador(jogadorId),
    queryFn: () => verJogador(jogadorId),
    retry: false,
  });
  const cobrancas = useQuery({
    queryKey: chaveDasCobrancas(jogadorId),
    queryFn: () => buscarDoJogador(jogadorId),
    retry: false,
    gcTime: 0,
  });

  if (jogador.isPending) {
    return <Carregando />;
  }
  if (jogador.isError) {
    return (
      <Erro
        aoTentar={() => {
          void jogador.refetch();
        }}
      />
    );
  }

  const hoje = sessao.data?.hoje ?? null;
  const dados = jogador.data;
  let conteudo;
  if (cobrancas.isPending) {
    conteudo = <Carregando />;
  } else if (cobrancas.isError) {
    conteudo = (
      <Erro
        aoTentar={() => {
          void cobrancas.refetch();
        }}
      />
    );
  } else if (cobrancas.data.length === 0) {
    conteudo = (
      <div className="vazio">
        <p>{T.vazio}</p>
      </div>
    );
  } else {
    const visiveis = cobrancas.data.filter(
      (c) => filtro === "todas" || situacaoNaTela(c) === filtro,
    );
    conteudo = (
      <>
        <form
          className="barra-filtros"
          onSubmit={(evento) => {
            evento.preventDefault();
          }}
        >
          <div className="campo">
            <label htmlFor="t15-situacao">{T.filtroSituacao}</label>
            <select
              id="t15-situacao"
              value={filtro}
              onChange={(evento) => {
                setFiltro(evento.target.value as Filtro);
              }}
            >
              {/* Rótulo no atributo label: o nome da opção não se confunde com a etiqueta da cobrança. */}
              {(Object.keys(T.situacoes) as Filtro[]).map((opcao) => (
                <option key={opcao} value={opcao} label={T.situacoes[opcao]} />
              ))}
            </select>
          </div>
        </form>
        {visiveis.length === 0 ? (
          <div className="vazio" role="status">
            <p>{T.vazioComFiltro}</p>
          </div>
        ) : (
          visiveis.map((cobranca) => (
            <CartaoDaCobranca
              key={cobranca.id}
              cobranca={cobranca}
              hoje={hoje}
              jogador={dados.nome}
            />
          ))
        )}
      </>
    );
  }

  return (
    <>
      <p className="pequeno">
        <Link to="/cobrancas">{T.migalha}</Link> ›{" "}
        <Link to={`/jogadores/${String(dados.id)}`}>{dados.nome}</Link> ›
      </p>
      <div className="cabecalho cabecalho-comum">
        <div>
          <h1>{T.titulo(dados.nome)}</h1>
          <p className="sub">
            {T.tipos[dados.tipo]} ·{" "}
            <span className={dados.ativo ? "etq sucesso" : "etq"}>
              {dados.ativo ? T.ativo : T.inativo}
            </span>
          </p>
        </div>
      </div>
      <BeneficioAtual jogador={dados} />
      <ProvedorDeAcoesDaTela>{conteudo}</ProvedorDeAcoesDaTela>
    </>
  );
}
