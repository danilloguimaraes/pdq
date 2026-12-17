// T-13 Cobranças em aberto (UC-11; protótipo t13-cobrancas.html). Lista de CT-API-25 agrupada por jogador, com pago,
// saldo, vencida, totais e N calculados pelo servidor (RN-56, RN-57, RN-62, RN-81). O filtro de tipo vai ao
// servidor; a busca por jogador filtra os grupos recebidos pelo nome (A1).
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Link } from "react-router";
import {
  buscarEmAberto,
  chaveEmAberto,
  type CobrancaEmAberto,
  type GrupoDoJogador,
  type TipoDeCobranca,
} from "../../api/cobrancas.ts";
import { dataCurta } from "../../util/datas.ts";
import { reais } from "../../util/dinheiro.ts";
import { porPartidas } from "../../util/partidas.ts";
import { chaveDeNome } from "../../util/textos.ts";
import { ProvedorDeAcoesDaTela } from "../../componentes/ProvedorDeAcoesDaTela.tsx";
import { BotaoPagarEmDinheiro } from "../d01-pagamento/BotaoPagarEmDinheiro.tsx";
import { AcaoDispensar } from "../d02-dispensar/AcaoDispensar.tsx";
import { TEXTOS_PAGAMENTO } from "../d01-pagamento/textos.ts";
import { mesDaReferencia, textoDoJogo } from "./referencia.ts";
import { TEXTOS_COBRANCAS as T } from "./textos.ts";

function Referencia({ cobranca }: { cobranca: CobrancaEmAberto }) {
  const { referencia } = cobranca;
  if (referencia.jogo !== undefined) {
    return <Link to={`/jogos/${String(referencia.jogo.id)}`}>{textoDoJogo(referencia.jogo)}</Link>;
  }
  const mes = mesDaReferencia(referencia);
  return (
    <>
      {mes}
      {cobranca.partidas !== null && (
        <span className="sub-linha">
          {porPartidas(cobranca.valorCentavos, cobranca.partidas.n, mes)}
        </span>
      )}
    </>
  );
}

function LinhaDaCobranca({ cobranca, jogador }: { cobranca: CobrancaEmAberto; jogador: string }) {
  return (
    <tr className={cobranca.vencida ? "vencida" : undefined}>
      <td>{T.tipos[cobranca.tipo]}</td>
      <td>
        <Referencia cobranca={cobranca} />
      </td>
      <td className="valor">
        {reais(cobranca.valorCentavos)}
        {cobranca.beneficio !== null && (
          <span className="sub-linha">
            {T.abatimento(reais(cobranca.valorCheioCentavos), cobranca.beneficio.percentual)}
          </span>
        )}
      </td>
      <td className="valor">{reais(cobranca.pagoCentavos)}</td>
      <td className="valor">{reais(cobranca.saldoCentavos)}</td>
      <td>
        {dataCurta(cobranca.vencimento)}
        {cobranca.vencida && (
          <>
            {" "}
            <span className="etq erro">{T.vencida}</span>
          </>
        )}
      </td>
      <td>
        <div className="acoes">
          <BotaoPagarEmDinheiro cobranca={cobranca} jogador={jogador} />
          <AcaoDispensar cobranca={cobranca} jogador={jogador} />
        </div>
      </td>
    </tr>
  );
}

function Tabela({ grupos, total }: { grupos: GrupoDoJogador[]; total: number }) {
  return (
    <div className="tabela-moldura">
      <table>
        <thead>
          <tr>
            <th scope="col">{T.colunaTipo}</th>
            <th scope="col">{T.colunaReferencia}</th>
            <th scope="col" className="valor">
              {T.colunaValor}
            </th>
            <th scope="col" className="valor">
              {T.colunaPago}
            </th>
            <th scope="col" className="valor">
              {T.colunaSaldo}
            </th>
            <th scope="col">{T.colunaVencimento}</th>
            <th scope="col">
              <span className="so-leitor">{TEXTOS_PAGAMENTO.colunaAcoes}</span>
            </th>
          </tr>
        </thead>
        <tbody>
          {grupos.map((grupo) => (
            <GrupoDaTabela key={grupo.jogador.id} grupo={grupo} />
          ))}
        </tbody>
        <tfoot>
          <tr>
            <td colSpan={4}>{T.totalGeral}</td>
            <td className="valor">{reais(total)}</td>
            <td></td>
            <td></td>
          </tr>
        </tfoot>
      </table>
    </div>
  );
}

function GrupoDaTabela({ grupo }: { grupo: GrupoDoJogador }) {
  return (
    <>
      <tr className="grupo">
        <th scope="rowgroup" colSpan={4}>
          <Link to={`/jogadores/${String(grupo.jogador.id)}/cobrancas`}>{grupo.jogador.nome}</Link>
        </th>
        <th className="valor">{reais(grupo.totalSaldoCentavos)}</th>
        <th></th>
        <th></th>
      </tr>
      {grupo.cobrancas.map((cobranca) => (
        <LinhaDaCobranca key={cobranca.id} cobranca={cobranca} jogador={grupo.jogador.nome} />
      ))}
    </>
  );
}

function Totais({ grupos, total }: { grupos: GrupoDoJogador[]; total: number }) {
  const cobrancas = grupos.flatMap((g) => g.cobrancas);
  return (
    <div className="grade-3" style={{ marginBottom: "16px" }}>
      <div className="cartao">
        <span className="fraco">{T.totalEmAberto}</span>
        <div className="numero-grande">{reais(total)}</div>
      </div>
      <div className="cartao">
        <span className="fraco">{T.cobrancas}</span>
        <div className="numero-grande">{cobrancas.length}</div>
      </div>
      <div className="cartao">
        <span className="fraco">{T.vencidas}</span>
        <div className="numero-grande">{cobrancas.filter((c) => c.vencida).length}</div>
      </div>
    </div>
  );
}

export function TelaCobrancas() {
  const [tipo, setTipo] = useState<TipoDeCobranca | null>(null);
  const [busca, setBusca] = useState("");
  const consulta = useQuery({
    queryKey: chaveEmAberto(tipo),
    queryFn: () => buscarEmAberto(tipo),
    gcTime: 0,
  });

  const chave = chaveDeNome(busca);
  const comFiltros = tipo !== null || chave !== "";

  let conteudo;
  if (consulta.isPending) {
    conteudo = (
      <div className="cartao" aria-busy="true">
        <span className="so-leitor">{T.carregando}</span>
        <span className="esqueleto" style={{ width: "30%", height: "28px" }}></span>
        <span className="esqueleto" style={{ width: "95%" }}></span>
        <span className="esqueleto" style={{ width: "95%" }}></span>
      </div>
    );
  } else if (consulta.isError) {
    conteudo = (
      <div className="msg erro" role="alert">
        <p>{T.erro}</p>
        <button
          className="btn sec peq"
          type="button"
          onClick={() => {
            void consulta.refetch();
          }}
        >
          {T.tentarDeNovo}
        </button>
      </div>
    );
  } else {
    const grupos =
      chave === ""
        ? consulta.data.grupos
        : consulta.data.grupos.filter((g) => chaveDeNome(g.jogador.nome).includes(chave));
    const total =
      chave === ""
        ? consulta.data.totalGeralCentavos
        : grupos.reduce((soma, g) => soma + g.totalSaldoCentavos, 0);
    conteudo =
      grupos.length === 0 ? (
        <div className="vazio" role="status">
          <p>{comFiltros ? T.vazioComFiltros : T.vazio}</p>
        </div>
      ) : (
        <>
          <Totais grupos={grupos} total={total} />
          <Tabela grupos={grupos} total={total} />
        </>
      );
  }

  return (
    <>
      <div className="cabecalho">
        <h1>{T.titulo}</h1>
      </div>
      <form
        className="barra-filtros"
        role="search"
        onSubmit={(evento) => {
          evento.preventDefault();
        }}
      >
        <div className="campo">
          <label htmlFor="t13-tipo">{T.filtroTipo}</label>
          <select
            id="t13-tipo"
            value={tipo ?? ""}
            onChange={(evento) => {
              const valor = evento.target.value;
              setTipo(valor === "mensalidade" || valor === "avulso" ? valor : null);
            }}
          >
            <option value="">{T.tipoTodos}</option>
            <option value="mensalidade">{T.tipos.mensalidade}</option>
            <option value="avulso">{T.tipos.avulso}</option>
          </select>
        </div>
        <div className="campo">
          <label htmlFor="t13-jogador">{T.filtroJogador}</label>
          <input
            id="t13-jogador"
            type="search"
            placeholder={T.buscarJogador}
            value={busca}
            onChange={(evento) => {
              setBusca(evento.target.value);
            }}
          />
        </div>
      </form>
      <ProvedorDeAcoesDaTela>{conteudo}</ProvedorDeAcoesDaTela>
    </>
  );
}
