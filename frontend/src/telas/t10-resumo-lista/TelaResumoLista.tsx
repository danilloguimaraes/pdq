// T-10 Resumo da lista (UC-05 passos 16 a 20, E7, A6; UC-17 RN-83, RN-84; protótipo t10-resumo-lista.html).
// Mostra a prévia calculada pelo servidor (CT-API-20) e grava tudo numa só confirmação (CT-API-21).
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Navigate, useLocation, useNavigate } from "react-router";
import { ErroDaApi } from "../../api/cliente.ts";
import { CHAVE_JOGADORES } from "../../api/jogadores.ts";
import { CHAVE_JOGOS, chaveDoJogo, type JogoCompleto } from "../../api/jogos.ts";
import { confirmarLista, type CobrancaACriar, type PreviaDaLista } from "../../api/lista.ts";
import { dataCurta } from "../../util/datas.ts";
import { reais } from "../../util/dinheiro.ts";
import { chaveDeNome } from "../../util/textos.ts";
import type { EstadoDeJogos } from "../t06-jogos/TelaJogos.tsx";
import {
  apagarRascunho,
  caminhoDaLista,
  lerRascunho,
  nomeDaPosicao,
  nomeDoJogador,
  nomeDoTipo,
  pedidoDaConferencia,
  type Conferencia,
  type EstadoDaLista,
  type ItemDaConferencia,
} from "../t09-lista-do-jogo/conferencia.ts";
import { useSaidaDaConferencia } from "../t09-lista-do-jogo/SaidaDaConferencia.tsx";
import { tituloDoJogo, useJogoDaLista } from "../t09-lista-do-jogo/jogoDaLista.ts";
import { DialogoDeDescarte, Etapas, TituloDoJogo } from "../t09-lista-do-jogo/TelaLista.tsx";
import { TEXTOS_LISTA as T } from "../t09-lista-do-jogo/textos.ts";

function valorDaCobranca(cobranca: CobrancaACriar): string {
  const cheio = reais(cobranca.valorCheioCentavos);
  if (cobranca.isenta) return T.isentaAGerar(cheio);
  if (cobranca.beneficio !== null) {
    return T.valorComBeneficio(reais(cobranca.valorCentavos), cheio, cobranca.beneficio.percentual);
  }
  return reais(cobranca.valorCentavos);
}

function porQueDoApelido(texto: string, itens: readonly ItemDaConferencia[]): string {
  const chave = chaveDeNome(texto);
  const item = itens.find((outro) => chaveDeNome(outro.nomeComoEscrito) === chave);
  if (item === undefined) return T.porQueEscolhido;
  if (item.novo !== null) return T.porQueCadastrado;
  if (item.classificacao === "duvida") return T.porQueDuvida;
  if (item.classificacao === "novo") return T.porQueLigado;
  return T.porQueTrocado;
}

function NomesDaSituacao({ itens }: { itens: readonly ItemDaConferencia[] }) {
  if (itens.length === 0) return null;
  return (
    <p className="pequeno fraco">{itens.map((item) => nomeDoJogador(item) ?? "").join(", ")}</p>
  );
}

function Resumo({
  jogo,
  conferencia,
  previa,
}: {
  jogo: JogoCompleto;
  conferencia: Conferencia;
  previa: PreviaDaLista;
}) {
  const navegar = useNavigate();
  const clienteDeConsultas = useQueryClient();
  const jogoId = jogo.id;
  const [erro, setErro] = useState(false);
  const [descartando, setDescartando] = useState(false);
  const { liberar, dialogo: dialogoDeSaida } = useSaidaDaConferencia(jogoId, true);

  const gravacao = useMutation({
    mutationFn: () => confirmarLista(jogoId, pedidoDaConferencia(conferencia)),
    onMutate: () => {
      setErro(false);
    },
    onSuccess: async (resultado) => {
      liberar();
      apagarRascunho(jogoId);
      await Promise.all([
        clienteDeConsultas.invalidateQueries({ queryKey: chaveDoJogo(jogoId) }),
        clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_JOGOS }),
        clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_JOGADORES }),
      ]);
      const estado: EstadoDeJogos = {
        mensagem: T.listaGravada(resultado.cobrancasCriadas, resultado.cobrancasIsentas),
      };
      await navegar(`/jogos/${String(jogoId)}`, { state: estado });
    },
    onError: (falha) => {
      if (falha instanceof ErroDaApi && falha.problema.status === 401) return;
      setErro(true);
    },
  });

  const presentes = conferencia.itens.filter((item) => item.situacao === "presente");
  const faltas = conferencia.itens.filter((item) => item.situacao === "falta");
  const reservas = conferencia.itens.filter((item) => item.situacao === "reserva");
  const totalCobrado = previa.cobrancasACriar.reduce((soma, c) => soma + c.valorCentavos, 0);
  const ocupado = gravacao.isPending;

  return (
    <>
      {erro && (
        <div className="msg erro" role="alert">
          {T.erroGravar}
        </div>
      )}
      <TituloDoJogo jogo={jogo}>
        <h1>{T.t10Titulo}</h1>
        <p className="sub">{T.t10Sub(tituloDoJogo(jogo))}</p>
      </TituloDoJogo>
      <Etapas atual={3} />

      <div className="grade-3">
        <div className="cartao">
          <span className="fraco">{T.presentes}</span>
          <div className="numero-grande">{previa.totais.presentes}</div>
          <NomesDaSituacao itens={presentes} />
        </div>
        <div className="cartao">
          <span className="fraco">{T.faltas}</span>
          <div className="numero-grande">{previa.totais.faltas}</div>
          <NomesDaSituacao itens={faltas} />
        </div>
        <div className="cartao">
          <span className="fraco">{T.reservas}</span>
          <div className="numero-grande">{previa.totais.reservas}</div>
          <NomesDaSituacao itens={reservas} />
        </div>
      </div>

      <section className="cartao">
        <h2>{T.jogadoresNovos(previa.jogadoresNovos.length)}</h2>
        {previa.jogadoresNovos.length === 0 ? (
          <p className="fraco">{T.nenhumJogadorNovo}</p>
        ) : (
          <table>
            <thead>
              <tr>
                <th scope="col">{T.colunaNome}</th>
                <th scope="col">{T.colunaTipo}</th>
                <th scope="col">{T.colunaPosicao}</th>
                <th scope="col">{T.colunaConvidadoPor}</th>
                <th scope="col">{T.colunaComoEscrito}</th>
              </tr>
            </thead>
            <tbody>
              {previa.jogadoresNovos.map((novo, i) => (
                <tr key={`${novo.nome}-${String(i)}`}>
                  <td>{novo.nome}</td>
                  <td>{nomeDoTipo(novo.tipo)}</td>
                  <td>{nomeDaPosicao(novo.posicaoPadrao)}</td>
                  <td>{novo.convidante?.nome ?? "—"}</td>
                  <td className="mono">{novo.nomeComoEscrito}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      <section className="cartao">
        <h2>{T.apelidosNovos(previa.apelidosNovos.length)}</h2>
        {previa.apelidosNovos.length === 0 ? (
          <p className="fraco">{T.nenhumApelidoNovo}</p>
        ) : (
          <>
            <table>
              <thead>
                <tr>
                  <th scope="col">{T.colunaTexto}</th>
                  <th scope="col">{T.colunaJogador}</th>
                  <th scope="col">{T.colunaOrigem}</th>
                  <th scope="col">{T.colunaPorQue}</th>
                </tr>
              </thead>
              <tbody>
                {previa.apelidosNovos.map((apelido, i) => (
                  <tr key={`${apelido.texto}-${String(i)}`}>
                    <td className="mono">{apelido.texto}</td>
                    <td>
                      {apelido.jogador.nome}
                      {apelido.jogador.novo && (
                        <>
                          {" "}
                          <span className="etq info">{T.novo}</span>
                        </>
                      )}
                    </td>
                    <td>{T.origemLista}</td>
                    <td>
                      {porQueDoApelido(apelido.texto, conferencia.itens)}
                      {apelido.avisoOutroJogador !== null &&
                        ` · ${T.apelidoDeOutro(apelido.avisoOutroJogador.nome)}`}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            <p className="pequeno fraco" style={{ marginTop: "8px" }}>
              {T.cadaTextoViraApelido}
            </p>
          </>
        )}
      </section>

      <section className="cartao">
        <h2>{T.cobrancasAGerar(previa.cobrancasACriar.length)}</h2>
        {previa.cobrancasACriar.length === 0 ? (
          <p className="fraco">{T.nenhumaCobranca}</p>
        ) : (
          <table>
            <thead>
              <tr>
                <th scope="col">{T.colunaJogador}</th>
                <th scope="col" className="valor">
                  {T.colunaValor}
                </th>
                <th scope="col">{T.colunaVencimento}</th>
              </tr>
            </thead>
            <tbody>
              {previa.cobrancasACriar.map((cobranca, i) => (
                <tr key={`${cobranca.jogador.nome}-${String(i)}`}>
                  <td>
                    {cobranca.jogador.nome}
                    {cobranca.jogador.novo && (
                      <>
                        {" "}
                        <span className="etq info">{T.novo}</span>
                      </>
                    )}
                  </td>
                  <td className="valor">{valorDaCobranca(cobranca)}</td>
                  <td>{dataCurta(cobranca.vencimento)}</td>
                </tr>
              ))}
            </tbody>
            <tfoot>
              <tr>
                <td>{T.total}</td>
                <td className="valor">{reais(totalCobrado)}</td>
                <td />
              </tr>
            </tfoot>
          </table>
        )}
        <p className="pequeno fraco" style={{ marginTop: "8px" }}>
          {T.semCobrancaPorJogo}
        </p>
      </section>

      <div className="acoes" role={ocupado ? "status" : undefined}>
        <button
          className="btn"
          type="button"
          disabled={ocupado}
          onClick={() => {
            gravacao.mutate();
          }}
        >
          {ocupado ? T.gravando : T.confirmarEGravar}
        </button>
        <button
          className="btn sec"
          type="button"
          disabled={ocupado}
          onClick={() => {
            const estado: EstadoDaLista = { continuar: true };
            void navegar(caminhoDaLista(jogoId), { state: estado });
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
        <DialogoDeDescarte
          cancelar={T.cancelar}
          aoCancelar={() => {
            setDescartando(false);
          }}
          aoDescartar={() => {
            setDescartando(false);
            liberar();
            apagarRascunho(jogoId);
            void navegar(`/jogos/${String(jogoId)}`);
          }}
        />
      )}
      {dialogoDeSaida}
    </>
  );
}

export function TelaResumoLista() {
  const { jogoId, consulta } = useJogoDaLista();
  const local = useLocation();
  const previa = (local.state as EstadoDaLista | null)?.previa;
  const [rascunho] = useState(() => lerRascunho(jogoId));

  if (rascunho === null || previa === undefined) {
    // Sem prévia (recarga ou volta depois de entrar de novo): a revisão é refeita em T-09.
    return <Navigate to={caminhoDaLista(jogoId)} replace />;
  }
  if (consulta.isPending) return <p className="fraco">{T.carregando}</p>;
  if (consulta.isError) {
    return (
      <div className="msg erro" role="alert">
        {T.falhaCarregar}
      </div>
    );
  }
  return <Resumo jogo={consulta.data} conferencia={rascunho.conferencia} previa={previa} />;
}
