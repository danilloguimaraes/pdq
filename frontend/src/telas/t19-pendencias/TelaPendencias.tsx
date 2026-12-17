// T-19 Pendências (UC-13 passos 1, 2, 5, A1, A2; protótipo t19-pendencias.html). Lista de CT-API-31 com a cobrança e
// os pagamentos no estado atual (RN-73) e a dispensa feita pela tela, quando houver (RN-74). "Resolver" abre D-03.
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Link } from "react-router";
import { buscarPendencias, chaveDaLista, type Pendencia } from "../../api/pendencias.ts";
import { dataCurta, dataDoMomento } from "../../util/datas.ts";
import { reais } from "../../util/dinheiro.ts";
import { DialogoResolver } from "./DialogoResolver.tsx";
import { textoDoJogoDaPendencia, textoDoPagamento } from "./formato.ts";
import { TEXTOS_PENDENCIAS as T } from "./textos.ts";

const CLASSE_DA_SITUACAO = { aberta: "etq aviso", paga: "etq sucesso", dispensada: "etq" } as const;

function CobrancaNaLinha({ pendencia }: { pendencia: Pendencia }) {
  const { cobranca } = pendencia;
  const saldo = Math.max(0, cobranca.valorCentavos - cobranca.pagoCentavos);
  const resumo =
    cobranca.situacao === "dispensada"
      ? T.pago(reais(cobranca.pagoCentavos))
      : T.saldo(reais(saldo));
  return (
    <>
      {`${T.avulso} · ${reais(cobranca.valorCentavos)} · ${resumo}`}{" "}
      <span className={CLASSE_DA_SITUACAO[cobranca.situacao]}>
        {T.situacoesDaCobranca[cobranca.situacao]}
      </span>
      {cobranca.dispensa !== null && (
        <>
          <br />
          <span className="pequeno fraco">
            {T.dispensadaEm(dataCurta(cobranca.dispensa.data), cobranca.dispensa.motivo)}
          </span>
        </>
      )}
    </>
  );
}

function TabelaDeAbertas({
  pendencias,
  aoResolver,
}: {
  pendencias: Pendencia[];
  aoResolver: (id: number) => void;
}) {
  return (
    <div className="tabela-moldura">
      <table>
        <thead>
          <tr>
            <th scope="col">{T.colunaJogo}</th>
            <th scope="col">{T.colunaJogador}</th>
            <th scope="col">{T.colunaCobranca}</th>
            <th scope="col">{T.colunaPagamentos}</th>
            <th scope="col">{T.colunaMotivo}</th>
            <th scope="col">{T.colunaCriadaEm}</th>
            <th scope="col">
              <span className="so-leitor">{T.colunaAcoes}</span>
            </th>
          </tr>
        </thead>
        <tbody>
          {pendencias.map((pendencia) => (
            <tr key={pendencia.id}>
              <td>
                <Link to={`/jogos/${String(pendencia.jogo.id)}`}>
                  {textoDoJogoDaPendencia(pendencia)}
                </Link>
              </td>
              <td>
                <Link to={`/jogadores/${String(pendencia.jogador.id)}/cobrancas`}>
                  {pendencia.jogador.nome}
                </Link>
              </td>
              <td>
                <CobrancaNaLinha pendencia={pendencia} />
              </td>
              <td>
                {pendencia.pagamentos.length === 0
                  ? T.semPagamento
                  : pendencia.pagamentos.map((pagamento) => (
                      <div key={pagamento.id}>{textoDoPagamento(pagamento)}</div>
                    ))}
              </td>
              <td>{pendencia.motivo}</td>
              <td>{dataDoMomento(pendencia.criadaEm)}</td>
              <td>
                <button
                  className="btn sec peq"
                  type="button"
                  onClick={() => {
                    aoResolver(pendencia.id);
                  }}
                >
                  {T.resolver}
                </button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function TabelaComResolvidas({ pendencias }: { pendencias: Pendencia[] }) {
  return (
    <div className="tabela-moldura">
      <table>
        <thead>
          <tr>
            <th scope="col">{T.colunaJogo}</th>
            <th scope="col">{T.colunaJogador}</th>
            <th scope="col">{T.colunaCobranca}</th>
            <th scope="col">{T.colunaSituacao}</th>
            <th scope="col">{T.colunaDecisao}</th>
            <th scope="col">{T.colunaResolvidaEm}</th>
          </tr>
        </thead>
        <tbody>
          {pendencias.map((pendencia) => (
            <tr key={pendencia.id}>
              <td>
                <Link to={`/jogos/${String(pendencia.jogo.id)}`}>
                  {textoDoJogoDaPendencia(pendencia)}
                </Link>
              </td>
              <td>
                <Link to={`/jogadores/${String(pendencia.jogador.id)}/cobrancas`}>
                  {pendencia.jogador.nome}
                </Link>
              </td>
              <td>{`${T.avulso} · ${reais(pendencia.cobranca.valorCentavos)}`}</td>
              <td>
                <span className={pendencia.situacao === "aberta" ? "etq aviso" : "etq"}>
                  {T.situacoesDaPendencia[pendencia.situacao]}
                </span>
              </td>
              <td>
                {pendencia.resolucao === null ? T.vazioNaColuna : T.decisoes[pendencia.resolucao]}
              </td>
              <td>
                {pendencia.resolvidaEm === null
                  ? T.vazioNaColuna
                  : dataDoMomento(pendencia.resolvidaEm)}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function TelaPendencias() {
  const [comResolvidas, setComResolvidas] = useState(false);
  const [resolvendo, setResolvendo] = useState<number | null>(null);
  const [resolvida, setResolvida] = useState(false);
  const consulta = useQuery({
    queryKey: chaveDaLista(comResolvidas),
    queryFn: () => buscarPendencias(comResolvidas),
    gcTime: 0,
  });
  const emResolucao =
    resolvendo === null ? undefined : consulta.data?.find((p) => p.id === resolvendo);

  let conteudo;
  if (consulta.isPending) {
    conteudo = (
      <div className="cartao" aria-busy="true">
        <span className="so-leitor">{T.carregando}</span>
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
  } else if (consulta.data.length === 0) {
    conteudo = (
      <div className="vazio">
        <p>{T.vazio}</p>
      </div>
    );
  } else if (comResolvidas) {
    conteudo = <TabelaComResolvidas pendencias={consulta.data} />;
  } else {
    conteudo = (
      <TabelaDeAbertas
        pendencias={consulta.data}
        aoResolver={(id) => {
          setResolvida(false);
          setResolvendo(id);
        }}
      />
    );
  }

  return (
    <>
      <div className="cabecalho">
        <div>
          <h1>{T.titulo}</h1>
          <p className="sub">{T.subtitulo}</p>
        </div>
      </div>
      {resolvida && (
        <div className="msg sucesso" role="status">
          {T.sucesso}
        </div>
      )}
      <form
        className="barra-filtros"
        onSubmit={(evento) => {
          evento.preventDefault();
        }}
      >
        <label className="opcao">
          <input
            type="checkbox"
            checked={comResolvidas}
            onChange={(evento) => {
              setComResolvidas(evento.target.checked);
            }}
          />{" "}
          {T.mostrarResolvidas}
        </label>
      </form>
      {conteudo}
      {emResolucao !== undefined && (
        <DialogoResolver
          pendencia={emResolucao}
          aoCancelar={() => {
            setResolvendo(null);
          }}
          aoResolver={() => {
            setResolvendo(null);
            setResolvida(true);
          }}
        />
      )}
    </>
  );
}
