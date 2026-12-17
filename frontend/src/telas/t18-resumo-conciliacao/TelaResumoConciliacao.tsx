// T-18 Resumo da conciliação (UC-10 passos 12 a 14, E6, A7; RN-51, RN-53, RN-55; protótipo
// t18-resumo-conciliacao.html). Mostra a prévia calculada pelo servidor (CT-API-38) e grava tudo numa só confirmação
// (CT-API-39). Sem a prévia na navegação (recarga ou volta de T-01), retorna a T-17, que restaura o rascunho.
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Navigate, useLocation, useNavigate, useParams } from "react-router";
import { ErroDaApi } from "../../api/cliente.ts";
import {
  CHAVE_EXTRATOS,
  confirmarConciliacao,
  listarExtratos,
  type CobrancaCitada,
  type PedidoDeConciliacao,
  type PreviaDaConciliacao,
} from "../../api/extratos.ts";
import { CHAVE_JOGADORES } from "../../api/jogadores.ts";
import { Dialogo } from "../../componentes/Dialogo.tsx";
import { reais } from "../../util/dinheiro.ts";
import type { EstadoDeExtratos } from "../t16-extratos/TelaExtratos.tsx";
import { TEXTOS_EXTRATOS as T } from "../t16-extratos/textos.ts";
import {
  apagarRascunho,
  caminhoDaConferencia,
  descricaoDaCobranca,
  type EntradaDoResumo,
  type EstadoDaConciliacao,
} from "../t17-conciliacao/conferencia.ts";
import { useSaidaDaConciliacao } from "../t17-conciliacao/SaidaDaConciliacao.tsx";

function ListaDeCobrancas({ cobrancas }: { cobrancas: readonly CobrancaCitada[] }) {
  if (cobrancas.length === 0) return <p className="fraco">{T.nenhuma}</p>;
  return (
    <ul className="lista-simples">
      {cobrancas.map((cobranca) => (
        <li key={cobranca.id}>
          <span>
            {cobranca.jogador.nome} · {descricaoDaCobranca(cobranca)}
          </span>
          <span className="num">{T.saldo(reais(cobranca.saldoCentavos))}</span>
        </li>
      ))}
    </ul>
  );
}

function Resumo({
  extratoId,
  previa,
  pedido,
  entradas,
  somentePendentes,
}: {
  extratoId: number;
  previa: PreviaDaConciliacao;
  pedido: PedidoDeConciliacao;
  entradas: readonly EntradaDoResumo[];
  somentePendentes: boolean;
}) {
  const navegar = useNavigate();
  const clienteDeConsultas = useQueryClient();
  const [erro, setErro] = useState<string | null>(null);
  const [descartando, setDescartando] = useState(false);
  const { liberar, dialogo: dialogoDeSaida } = useSaidaDaConciliacao(extratoId, true);
  const extratos = useQuery({ queryKey: CHAVE_EXTRATOS, queryFn: listarExtratos });
  const nome = extratos.data?.find((extrato) => extrato.id === extratoId)?.nomeArquivo ?? "";

  const confirmacao = useMutation({
    mutationFn: () => confirmarConciliacao(extratoId, pedido),
  });

  const porRef = new Map(entradas.map((entrada) => [entrada.ref, entrada] as const));
  const rotulo = (chave: string | null, entradaId: number | null) =>
    porRef.get(chave ?? String(entradaId))?.rotulo ?? "";
  const ignoradas = entradas.filter((entrada) => entrada.decisao === "ignorar");
  const pendentes = entradas.filter((entrada) => entrada.decisao === "pendente");
  const total = previa.pagamentos.reduce((soma, pagamento) => soma + pagamento.valorCentavos, 0);

  async function confirmar(): Promise<void> {
    setErro(null);
    try {
      const resultado = await confirmacao.mutateAsync();
      liberar();
      apagarRascunho(extratoId);
      void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_EXTRATOS });
      void clienteDeConsultas.invalidateQueries({ queryKey: ["cobrancas"] });
      void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_JOGADORES });
      const proximo: EstadoDeExtratos = {
        sucesso: {
          pagamentos: resultado.pagamentosRegistrados,
          pendentes: resultado.entradasPendentes,
        },
      };
      await navegar("/extratos", { state: proximo });
    } catch (falha) {
      if (falha instanceof ErroDaApi && falha.problema.status === 401) return;
      if (falha instanceof ErroDaApi && falha.problema.status === 409) {
        setErro(T.conciliacaoAlterada);
        return;
      }
      setErro(T.erroGravacao);
    }
  }

  async function voltar(): Promise<void> {
    const proximo: EstadoDaConciliacao = { continuar: true };
    await navegar(caminhoDaConferencia(extratoId, somentePendentes), { state: proximo });
  }

  async function descartar(): Promise<void> {
    setDescartando(false);
    liberar();
    apagarRascunho(extratoId);
    await navegar("/extratos");
  }

  const ocupado = confirmacao.isPending;

  return (
    <>
      {erro !== null && (
        <div className="msg erro" role="alert">
          {erro}
        </div>
      )}
      <div className="cabecalho">
        <div>
          <h1>{T.tituloResumo}</h1>
          <p className="sub">{T.subResumo(nome)}</p>
        </div>
      </div>

      <div className="grade-3">
        <div className="cartao">
          <span className="fraco">{T.conciliadas}</span>
          <div className="numero-grande">{previa.conciliadas}</div>
        </div>
        <div className="cartao">
          <span className="fraco">{T.ignoradas}</span>
          <div className="numero-grande">{previa.ignoradas}</div>
        </div>
        <div className="cartao">
          <span className="fraco">{T.pendentes}</span>
          <div className="numero-grande">{previa.pendentes}</div>
        </div>
      </div>

      <section className="cartao">
        <h2>{T.pagamentosAGravar(previa.pagamentos.length)}</h2>
        {previa.pagamentos.length === 0 ? (
          <p className="fraco">{T.nenhum}</p>
        ) : (
          <table>
            <thead>
              <tr>
                <th scope="col">{T.colEntrada}</th>
                <th scope="col">{T.colJogador}</th>
                <th scope="col">{T.colCobranca}</th>
                <th scope="col" className="valor">
                  {T.colValor}
                </th>
                <th scope="col">{T.colSituacaoDepois}</th>
              </tr>
            </thead>
            <tbody>
              {previa.pagamentos.map((pagamento, i) => (
                <tr key={`${String(pagamento.cobranca.id)}-${String(i)}`}>
                  <td>{rotulo(pagamento.chave, pagamento.entradaId)}</td>
                  <td>{pagamento.cobranca.jogador.nome}</td>
                  <td>{descricaoDaCobranca(pagamento.cobranca)}</td>
                  <td className="valor">{reais(pagamento.valorCentavos)}</td>
                  <td>
                    <span
                      className={pagamento.situacaoDepois === "paga" ? "etq sucesso" : "etq aviso"}
                    >
                      {pagamento.situacaoDepois === "paga" ? T.paga : T.aberta}
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
            <tfoot>
              <tr>
                <td colSpan={3}>{T.total}</td>
                <td className="valor">{reais(total)}</td>
                <td />
              </tr>
            </tfoot>
          </table>
        )}
      </section>

      <div className="grade-2">
        <section className="cartao">
          <h2>{T.ficamPagas(previa.cobrancasQueFicamPagas.length)}</h2>
          <ListaDeCobrancas cobrancas={previa.cobrancasQueFicamPagas} />
        </section>
        <section className="cartao">
          <h2>{T.comSaldo(previa.cobrancasComSaldo.length)}</h2>
          <ListaDeCobrancas cobrancas={previa.cobrancasComSaldo} />
        </section>
        <section className="cartao">
          <h2>{T.apelidosNovos(previa.apelidosNovos.length)}</h2>
          {previa.apelidosNovos.length === 0 ? (
            <p className="fraco">{T.nenhum}</p>
          ) : (
            <ul className="lista-simples">
              {previa.apelidosNovos.map((apelido) => (
                <li key={`${apelido.texto}-${String(apelido.jogador.id)}`}>
                  <span className="mono">{apelido.texto}</span>
                  <span>
                    {apelido.jogador.nome} · {T.origemExtrato}
                  </span>
                </li>
              ))}
            </ul>
          )}
        </section>
        <section className="cartao">
          <h2>{T.naoDistribuidos(previa.naoDistribuidos.length)}</h2>
          {previa.naoDistribuidos.length === 0 ? (
            <p className="fraco">{T.nenhum}</p>
          ) : (
            <>
              <ul className="lista-simples">
                {previa.naoDistribuidos.map((sobra, i) => (
                  <li key={`${sobra.chave ?? String(sobra.entradaId)}-${String(i)}`}>
                    <span>{rotulo(sobra.chave, sobra.entradaId)}</span>
                    <span className="num">{reais(sobra.valorCentavos)}</span>
                  </li>
                ))}
              </ul>
              <p className="pequeno fraco">{T.naoDistribuidosAjuda}</p>
            </>
          )}
        </section>
        <section className="cartao">
          <h2>{T.ignoradasTitulo(ignoradas.length)}</h2>
          {ignoradas.length === 0 ? (
            <p className="fraco">{T.nenhuma}</p>
          ) : (
            <ul className="lista-simples">
              {ignoradas.map((entrada) => (
                <li key={entrada.ref}>
                  <span>
                    {entrada.rotulo} · {reais(entrada.valorCentavos)}
                  </span>
                  <span className="fraco">{entrada.motivo ?? ""}</span>
                </li>
              ))}
            </ul>
          )}
        </section>
        <section className="cartao">
          <h2>{T.pendentesTitulo(pendentes.length)}</h2>
          {pendentes.length === 0 ? (
            <p className="fraco">{T.nenhuma}</p>
          ) : (
            <ul className="lista-simples">
              {pendentes.map((entrada) => (
                <li key={entrada.ref}>
                  <span>{entrada.rotulo}</span>
                  <span className="num">{reais(entrada.valorCentavos)}</span>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>

      <div className="acoes" role={ocupado ? "status" : undefined}>
        <button
          className="btn"
          type="button"
          disabled={ocupado}
          aria-busy={ocupado}
          onClick={() => {
            void confirmar();
          }}
        >
          {ocupado ? (
            <>
              <span className="giro" aria-hidden="true" /> {T.gravando}
            </>
          ) : (
            T.confirmarEGravar
          )}
        </button>
        <button
          className="btn sec"
          type="button"
          disabled={ocupado}
          onClick={() => {
            void voltar();
          }}
        >
          {T.voltarAConferencia}
        </button>
        <button
          className="btn perigo-sec"
          type="button"
          disabled={ocupado}
          onClick={() => {
            setDescartando(true);
          }}
        >
          {T.descartarConferencia}
        </button>
      </div>

      {descartando && (
        <Dialogo
          titulo={T.descartarConferencia}
          texto={T.descartarPergunta}
          cancelar={T.continuarConferindo}
          confirmar={T.descartar}
          perigo
          aoCancelar={() => {
            setDescartando(false);
          }}
          aoConfirmar={() => {
            void descartar();
          }}
        />
      )}
      {dialogoDeSaida}
    </>
  );
}

export function TelaResumoConciliacao() {
  const parametros = useParams();
  const local = useLocation();
  const estado = local.state as EstadoDaConciliacao | null;
  const extratoId = Number(parametros.id);
  if (!Number.isInteger(extratoId) || extratoId <= 0) return <Navigate to="/extratos" replace />;
  if (estado?.previa === undefined || estado.pedido === undefined) {
    return <Navigate to={caminhoDaConferencia(extratoId, false)} replace />;
  }
  return (
    <Resumo
      extratoId={extratoId}
      previa={estado.previa}
      pedido={estado.pedido}
      entradas={estado.entradas ?? []}
      somentePendentes={estado.somentePendentes === true}
    />
  );
}
