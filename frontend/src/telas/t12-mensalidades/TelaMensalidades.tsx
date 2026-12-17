// T-12 Gerar mensalidades (UC-08, UC-17; protótipo t12-mensalidades.html). Prévia por CT-API-23 e geração por
// CT-API-24. N de partidas, valores, benefício e vencimento vêm do servidor, calculados na hora (RN-81, RN-83).
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState, type ReactNode, type SyntheticEvent } from "react";
import { Link } from "react-router";
import { ErroDaApi } from "../../api/cliente.ts";
import {
  buscarPrevia,
  chaveDaPrevia,
  gerarMensalidades,
  type LinhaJaTem,
  type LinhaVaiReceber,
  type PartidaDoMes,
  type PreviaDeMensalidades,
} from "../../api/mensalidades.ts";
import { useSessao } from "../../app/sessao.ts";
import { dataCurta, diaEMes, mesDaData, mesDigitado, mesExibido } from "../../util/datas.ts";
import { reais } from "../../util/dinheiro.ts";
import { porPartidas } from "../../util/partidas.ts";
import { TEXTOS_MENSALIDADES as T } from "./textos.ts";

interface Sucesso {
  mes: string;
  geradas: number;
  isentas: number;
}

const CLASSE_DA_SITUACAO: Record<keyof typeof T.situacoes, string> = {
  aberta: "aviso",
  paga: "sucesso",
  isenta: "info",
  dispensada: "",
};

function LinhaDaPartida({ partida }: { partida: PartidaDoMes }) {
  const situacao = partida.situacao === "realizada" ? T.realizada : T.prevista;
  const classe = partida.situacao === "prevista" ? "prevista" : undefined;
  if (partida.jogo === null) {
    return (
      <li className={classe}>{`${diaEMes(partida.data)} · ${T.diaDeJogoSemJogo} · ${situacao}`}</li>
    );
  }
  const avulsa = partida.jogo.partidaAvulsa ? ` · ${T.partidaAvulsa}` : "";
  return (
    <li className={classe}>
      <Link to={`/jogos/${String(partida.jogo.id)}`}>
        {`${diaEMes(partida.data)} · ${partida.jogo.local.nome}`}
      </Link>
      {`${avulsa} · ${situacao}`}
    </li>
  );
}

function CartaoDoMes({ previa }: { previa: PreviaDeMensalidades }) {
  const mes = mesExibido(previa.mes);
  const { n, itens } = previa.partidas;
  const realizadas = itens.filter((p) => p.situacao === "realizada").length;
  const vencimento = previa.vaoReceber[0]?.vencimento;
  return (
    <section className="cartao" aria-labelledby="t12-cartao">
      <div className="destaque-mensalidade">
        <div>
          <h2 id="t12-cartao" style={{ marginBottom: "4px" }}>
            {T.cartao(mes)}
          </h2>
          <p className="numero-grande por-partidas" style={{ margin: 0 }}>
            {porPartidas(previa.configuracao.valorCentavos, n, mes)}
          </p>
        </div>
        {vencimento !== undefined && (
          <p className="fraco" style={{ margin: 0 }}>
            {T.vencimento(dataCurta(vencimento))}
          </p>
        )}
      </div>
      <h3 style={{ margin: "16px 0 4px" }}>{T.partidasDoMes}</h3>
      <p style={{ margin: 0 }}>{T.resumo(n, mes, realizadas, n - realizadas)}</p>
      {n > 0 && (
        <ul className="lista-partidas" aria-label={T.listaPartidas(mes)}>
          {itens.map((partida, indice) => (
            <LinhaDaPartida
              key={`${partida.data}-${String(partida.jogo?.id ?? indice)}`}
              partida={partida}
            />
          ))}
        </ul>
      )}
      <p className="pequeno fraco" style={{ margin: "8px 0 0" }}>
        {T.notaPartidas}
      </p>
    </section>
  );
}

function valorDaLinha(linha: LinhaVaiReceber, n: number, mes: string): string {
  const porN = porPartidas(linha.valorCentavos, n, mes);
  if (linha.isenta) {
    return T.isenta(porN, reais(linha.valorCheioCentavos));
  }
  if (linha.beneficio !== null) {
    return T.comAbatimento(porN, reais(linha.valorCheioCentavos), linha.beneficio.percentual);
  }
  return porN;
}

function TabelaVaoReceber({ previa }: { previa: PreviaDeMensalidades }) {
  const mes = mesExibido(previa.mes);
  return (
    <section className="cartao">
      <h2>{T.vaoReceber(previa.vaoReceber.length)}</h2>
      <table>
        <thead>
          <tr>
            <th scope="col">{T.colunaNome}</th>
            <th scope="col" className="valor">
              {T.colunaMensalidade}
            </th>
            <th scope="col">{T.colunaVencimento}</th>
          </tr>
        </thead>
        <tbody>
          {previa.vaoReceber.map((linha) => (
            <tr key={linha.jogador.id}>
              <td>{linha.jogador.nome}</td>
              <td className="valor">{valorDaLinha(linha, previa.partidas.n, mes)}</td>
              <td>{dataCurta(linha.vencimento)}</td>
            </tr>
          ))}
        </tbody>
        <tfoot>
          <tr>
            <td>{T.total}</td>
            <td className="valor">{reais(previa.totalCentavos)}</td>
            <td></td>
          </tr>
        </tfoot>
      </table>
    </section>
  );
}

function situacaoDaLinha(linha: LinhaJaTem): keyof typeof T.situacoes {
  return linha.isenta && linha.situacao === "paga" ? "isenta" : linha.situacao;
}

function TabelaJaTem({ linhas }: { linhas: LinhaJaTem[] }) {
  return (
    <section className="cartao">
      <h2>{T.jaTem(linhas.length)}</h2>
      <table>
        <thead>
          <tr>
            <th scope="col">{T.colunaNome}</th>
            <th scope="col">{T.colunaSituacao}</th>
          </tr>
        </thead>
        <tbody>
          {linhas.map((linha) => {
            const situacao = situacaoDaLinha(linha);
            return (
              <tr key={linha.cobrancaId}>
                <td>{linha.jogador.nome}</td>
                <td>
                  <span className={`etq ${CLASSE_DA_SITUACAO[situacao]}`.trim()}>
                    {T.situacoes[situacao]}
                  </span>
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </section>
  );
}

function Alertas({ previa }: { previa: PreviaDeMensalidades }) {
  const mes = mesExibido(previa.mes);
  const semDias = previa.alertas.some((a) => a.codigo === "sem_dias_de_jogo");
  const goleiros = previa.alertas.flatMap((a) =>
    a.codigo === "mensalista_goleiro" ? [a.jogador] : [],
  );
  return (
    <>
      {semDias && (
        <div className="msg aviso" role="status">
          {T.semDiasDeJogo(mes)}
          <Link to="/configuracoes/valores">{T.linkValores}</Link>.
        </div>
      )}
      {goleiros.length > 0 && (
        <div className="msg aviso" role="status">
          <strong>{T.alertas}</strong>
          <ul>
            {goleiros.map((jogador) => (
              <li key={jogador.id}>{T.alertaGoleiro(jogador.nome)}</li>
            ))}
          </ul>
        </div>
      )}
    </>
  );
}

function ErroDaPrevia({ erro, mes }: { erro: unknown; mes: string }) {
  let conteudo: ReactNode = T.erroDaPrevia;
  if (erro instanceof ErroDaApi) {
    const problema = erro.problema;
    if (problema.codigo === "sem_mensalidade_vigente") {
      const data = typeof problema.data === "string" ? problema.data : `${mes}-01`;
      conteudo = (
        <>
          {T.semVigente(dataCurta(data))}
          <Link to="/configuracoes/valores">{T.linkValores}</Link>.
        </>
      );
    } else if (problema.codigo === "sem_mensalistas") {
      conteudo = (
        <>
          {T.semMensalistas}
          <Link to="/jogadores">{T.linkJogadores}</Link>.
        </>
      );
    } else if (problema.codigo === "valor_com_beneficio_zerado") {
      const jogador = problema.jogador as { nome?: string } | undefined;
      conteudo = T.valorZerado(jogador?.nome ?? "");
    } else if (problema.codigo === "mes_invalido") {
      conteudo = T.mesInvalido;
    }
  }
  return (
    <div className="msg erro" role="alert">
      {conteudo}
    </div>
  );
}

export function TelaMensalidades() {
  const sessao = useSessao();
  const clienteDeConsultas = useQueryClient();
  const [digitado, setDigitado] = useState<string | null>(null);
  const [mesPedido, setMesPedido] = useState<string | null>(null);
  const [campoInvalido, setCampoInvalido] = useState(false);
  const [sucesso, setSucesso] = useState<Sucesso | null>(null);

  const textoDoCampo = digitado ?? (sessao.data === undefined ? "" : mesDaData(sessao.data.hoje));

  const consulta = useQuery({
    queryKey: chaveDaPrevia(mesPedido ?? ""),
    queryFn: () => buscarPrevia(mesPedido ?? ""),
    enabled: mesPedido !== null,
    retry: false,
    gcTime: 0,
  });

  const geracao = useMutation({ mutationFn: gerarMensalidades });

  function pedirPrevia(evento: SyntheticEvent<HTMLFormElement>): void {
    evento.preventDefault();
    setSucesso(null);
    geracao.reset();
    const mes = mesDigitado(textoDoCampo);
    if (mes === null) {
      setCampoInvalido(true);
      setMesPedido(null);
      return;
    }
    setCampoInvalido(false);
    if (mes === mesPedido) {
      void consulta.refetch();
    } else {
      setMesPedido(mes);
    }
  }

  async function gerar(mes: string): Promise<void> {
    try {
      const resultado = await geracao.mutateAsync(mes);
      setSucesso({ mes, geradas: resultado.geradas, isentas: resultado.isentas });
      setMesPedido(null);
      clienteDeConsultas.removeQueries({ queryKey: chaveDaPrevia(mes) });
    } catch {
      // A mensagem de erro fica na tela com a prévia (E3).
    }
  }

  const montando = mesPedido !== null && consulta.isFetching;
  const previa = mesPedido !== null && consulta.isSuccess && !montando ? consulta.data : null;

  return (
    <>
      <div className="cabecalho">
        <h1>{T.titulo}</h1>
      </div>
      {sucesso !== null && (
        <div className="msg sucesso" role="status">
          <span>
            {sucesso.geradas > 0
              ? T.sucesso(sucesso.geradas, mesExibido(sucesso.mes), sucesso.isentas)
              : T.nadaGerado(mesExibido(sucesso.mes))}
          </span>{" "}
          <Link to="/cobrancas">{T.verCobrancas}</Link>
        </div>
      )}
      <form className="barra-filtros" onSubmit={pedirPrevia} noValidate>
        <div className="campo">
          <label htmlFor="t12-mes">{T.mes}</label>
          <input
            id="t12-mes"
            value={textoDoCampo}
            size={8}
            inputMode="numeric"
            aria-invalid={campoInvalido}
            aria-describedby="t12-mes-ajuda"
            readOnly={montando}
            onChange={(evento) => {
              setDigitado(evento.target.value);
            }}
          />
          <span className={campoInvalido ? "msg-campo" : "ajuda"} id="t12-mes-ajuda">
            {campoInvalido ? T.mesInvalido : T.ajudaMes}
          </span>
        </div>
        <button className={previa === null ? "btn" : "btn sec"} type="submit" disabled={montando}>
          {montando ? (
            <>
              <span className="giro" aria-hidden="true"></span> {T.montando}
            </>
          ) : (
            T.verPrevia
          )}
        </button>
      </form>
      {mesPedido !== null && consulta.isError && !montando && (
        <ErroDaPrevia erro={consulta.error} mes={mesPedido} />
      )}
      {previa !== null && (
        <>
          {geracao.isError && (
            <div className="msg erro" role="alert">
              {T.erro}
            </div>
          )}
          {previa.vaoReceber.length === 0 && (
            <div className="msg info" role="status">
              {T.nadaAGerar(mesExibido(previa.mes))}
            </div>
          )}
          <CartaoDoMes previa={previa} />
          <Alertas previa={previa} />
          {previa.vaoReceber.length > 0 && <TabelaVaoReceber previa={previa} />}
          {previa.jaTem.length > 0 && <TabelaJaTem linhas={previa.jaTem} />}
          {previa.vaoReceber.length > 0 && (
            <div className="acoes">
              <button
                className="btn"
                type="button"
                disabled={geracao.isPending}
                onClick={() => {
                  void gerar(previa.mes);
                }}
              >
                {geracao.isPending ? (
                  <>
                    <span className="giro" aria-hidden="true"></span> {T.gerando}
                  </>
                ) : (
                  T.botao(previa.vaoReceber.length)
                )}
              </button>
            </div>
          )}
        </>
      )}
    </>
  );
}
