// T-10 Resumo da lista (UC-05 passos 16 a 20, E7, A6; UC-06 passos 4 a 6, A1, E3; UC-17 RN-83, RN-84;
// protótipo t10-resumo-lista.html). Mostra a prévia calculada pelo servidor (CT-API-20) e grava tudo numa só
// confirmação (CT-API-21). Na substituição (UC-06), mostra quem entra, sai e muda de situação, as cobranças a criar e a
// dispensar e as pendências a criar (RN-30).
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Navigate, useLocation, useNavigate } from "react-router";
import { ErroDaApi } from "../../api/cliente.ts";
import { CHAVE_JOGADORES } from "../../api/jogadores.ts";
import { CHAVE_JOGOS, chaveDoJogo, type JogoCompleto } from "../../api/jogos.ts";
import {
  confirmarLista,
  type CobrancaACriar,
  type CobrancaADispensar,
  type JogadorDaPrevia,
  type ListaConfirmada,
  type PreviaDaLista,
  type Secao,
  type SituacaoNaLista,
} from "../../api/lista.ts";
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
  NOME_DA_SECAO,
  pedidoDaConferencia,
  type Conferencia,
  type EstadoDaLista,
  type ItemDaConferencia,
} from "../t09-lista-do-jogo/conferencia.ts";
import { useSaidaDaConferencia } from "../t09-lista-do-jogo/SaidaDaConferencia.tsx";
import { tituloDoJogo, useJogoDaLista } from "../t09-lista-do-jogo/jogoDaLista.ts";
import {
  DialogoDeDescarte,
  Etapas,
  FaixaDeSubstituicao,
  TituloDoJogo,
} from "../t09-lista-do-jogo/TelaLista.tsx";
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

function NomeDoJogador({ jogador }: { jogador: JogadorDaPrevia }) {
  return (
    <>
      {jogador.nome}
      {jogador.novo && (
        <>
          {" "}
          <span className="etq info">{T.novo}</span>
        </>
      )}
    </>
  );
}

function BlocoDeJogadoresNovos({ previa }: { previa: PreviaDaLista }) {
  return (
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
  );
}

function BlocoDeApelidos({
  previa,
  conferencia,
}: {
  previa: PreviaDaLista;
  conferencia: Conferencia;
}) {
  return (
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
                    <NomeDoJogador jogador={apelido.jogador} />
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
  );
}

function TabelaDeCobrancasACriar({
  cobrancas,
  comTotal,
}: {
  cobrancas: readonly CobrancaACriar[];
  comTotal: boolean;
}) {
  const total = cobrancas.reduce((soma, c) => soma + c.valorCentavos, 0);
  return (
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
        {cobrancas.map((cobranca, i) => (
          <tr key={`${cobranca.jogador.nome}-${String(i)}`}>
            <td>
              <NomeDoJogador jogador={cobranca.jogador} />
            </td>
            <td className="valor">{valorDaCobranca(cobranca)}</td>
            <td>{dataCurta(cobranca.vencimento)}</td>
          </tr>
        ))}
      </tbody>
      {comTotal && (
        <tfoot>
          <tr>
            <td>{T.total}</td>
            <td className="valor">{reais(total)}</td>
            <td />
          </tr>
        </tfoot>
      )}
    </table>
  );
}

/** Corpo do resumo no registro (UC-05 passo 16). */
function CorpoDoRegistro({
  conferencia,
  previa,
}: {
  conferencia: Conferencia;
  previa: PreviaDaLista;
}) {
  const presentes = conferencia.itens.filter((item) => item.situacao === "presente");
  const faltas = conferencia.itens.filter((item) => item.situacao === "falta");
  const reservas = conferencia.itens.filter((item) => item.situacao === "reserva");
  return (
    <>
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

      <BlocoDeJogadoresNovos previa={previa} />
      <BlocoDeApelidos previa={previa} conferencia={conferencia} />

      <section className="cartao">
        <h2>{T.cobrancasAGerar(previa.cobrancasACriar.length)}</h2>
        {previa.cobrancasACriar.length === 0 ? (
          <p className="fraco">{T.nenhumaCobranca}</p>
        ) : (
          <TabelaDeCobrancasACriar cobrancas={previa.cobrancasACriar} comTotal />
        )}
        <p className="pequeno fraco" style={{ marginTop: "8px" }}>
          {T.semCobrancaPorJogo}
        </p>
      </section>
    </>
  );
}

function secaoESituacao(secao: Secao | null, situacao: SituacaoNaLista): string {
  const nomeDaSituacao = T.situacaoNaLista[situacao];
  return secao === null ? nomeDaSituacao : `${NOME_DA_SECAO[secao]} · ${nomeDaSituacao}`;
}

function valorADispensar(cobranca: CobrancaADispensar): string {
  const valor = reais(cobranca.valorCentavos);
  return cobranca.isenta ? T.isentaADispensar(valor) : valor;
}

/** Corpo do resumo na substituição (UC-06 passo 4, RN-29, RN-30). */
function CorpoDaSubstituicao({
  jogo,
  conferencia,
  previa,
}: {
  jogo: JogoCompleto;
  conferencia: Conferencia;
  previa: PreviaDaLista;
}) {
  const cobranca = T.cobrancaDoJogo(tituloDoJogo(jogo));

  function itemDoJogador(jogador: JogadorDaPrevia): ItemDaConferencia | undefined {
    return conferencia.itens.find((item) =>
      jogador.id !== null
        ? item.escolhido?.id === jogador.id
        : item.escolhido === null && item.novo?.nome.trim() === jogador.nome,
    );
  }

  function presencaAnterior(jogador: JogadorDaPrevia) {
    return jogo.presencas.find((presenca) => presenca.jogador.id === jogador.id);
  }

  return (
    <>
      <div className="grade-3">
        <section className="cartao">
          <h2>{T.entram(previa.entram.length)}</h2>
          {previa.entram.length === 0 ? (
            <p className="fraco">{T.ninguemEntra}</p>
          ) : (
            <ul className="lista-simples">
              {previa.entram.map((jogador, i) => {
                const item = itemDoJogador(jogador);
                return (
                  <li key={`${jogador.nome}-${String(i)}`}>
                    <span>
                      <NomeDoJogador jogador={jogador} />
                    </span>{" "}
                    {item !== undefined && (
                      <span className="fraco">{secaoESituacao(item.secao, item.situacao)}</span>
                    )}
                  </li>
                );
              })}
            </ul>
          )}
        </section>
        <section className="cartao">
          <h2>{T.saem(previa.saem.length)}</h2>
          {previa.saem.length === 0 ? (
            <p className="fraco">{T.ninguemSai}</p>
          ) : (
            <ul className="lista-simples">
              {previa.saem.map((jogador, i) => {
                const anterior = presencaAnterior(jogador);
                return (
                  <li key={`${jogador.nome}-${String(i)}`}>
                    <span>{jogador.nome}</span>{" "}
                    {anterior !== undefined && (
                      <span className="fraco">
                        {`era ${secaoESituacao(anterior.secao, anterior.situacao)}`}
                      </span>
                    )}
                  </li>
                );
              })}
            </ul>
          )}
        </section>
        <section className="cartao">
          <h2>{T.mudamDeSituacao(previa.mudamDeSituacao.length)}</h2>
          {previa.mudamDeSituacao.length === 0 ? (
            <p className="fraco">{T.ninguemMuda}</p>
          ) : (
            <ul className="lista-simples">
              {previa.mudamDeSituacao.map((mudanca, i) => (
                <li key={`${mudanca.jogador.nome}-${String(i)}`}>
                  <span>{mudanca.jogador.nome}</span>{" "}
                  <span>
                    {T.situacaoNaLista[mudanca.de]} →{" "}
                    <span className={mudanca.para === "falta" ? "etq erro" : "etq"}>
                      {T.situacaoNaLista[mudanca.para]}
                    </span>
                  </span>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>

      {previa.jogadoresNovos.length > 0 && <BlocoDeJogadoresNovos previa={previa} />}
      <BlocoDeApelidos previa={previa} conferencia={conferencia} />

      <section className="cartao">
        <h2>{T.cobrancasACriar(previa.cobrancasACriar.length)}</h2>
        {previa.cobrancasACriar.length === 0 ? (
          <p className="fraco">{T.nenhumaCobrancaACriar}</p>
        ) : (
          <>
            <TabelaDeCobrancasACriar cobrancas={previa.cobrancasACriar} comTotal={false} />
            <p className="pequeno fraco" style={{ marginTop: "8px" }}>
              {T.beneficioDeHoje}
            </p>
          </>
        )}
      </section>

      <section className="cartao">
        <h2>{T.cobrancasADispensar(previa.cobrancasADispensar.length)}</h2>
        {previa.cobrancasADispensar.length === 0 ? (
          <p className="fraco">{T.nenhumaCobrancaADispensar}</p>
        ) : (
          <table>
            <thead>
              <tr>
                <th scope="col">{T.colunaJogador}</th>
                <th scope="col">{T.colunaCobranca}</th>
                <th scope="col" className="valor">
                  {T.colunaValor}
                </th>
                <th scope="col">{T.colunaMotivo}</th>
              </tr>
            </thead>
            <tbody>
              {previa.cobrancasADispensar.map((dispensa) => (
                <tr key={dispensa.cobrancaId}>
                  <td>{dispensa.jogador.nome}</td>
                  <td>{cobranca}</td>
                  <td className="valor">{valorADispensar(dispensa)}</td>
                  <td>
                    {dispensa.isenta
                      ? `${dispensa.motivo} · ${T.isentaSemPendencia}`
                      : dispensa.motivo}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      <section className="cartao">
        <h2>{T.pendenciasACriar(previa.pendenciasACriar.length)}</h2>
        {previa.pendenciasACriar.length === 0 ? (
          <p className="fraco">{T.nenhumaPendenciaACriar}</p>
        ) : (
          <>
            <table>
              <thead>
                <tr>
                  <th scope="col">{T.colunaJogador}</th>
                  <th scope="col">{T.colunaCobranca}</th>
                  <th scope="col" className="valor">
                    {T.colunaJaPago}
                  </th>
                </tr>
              </thead>
              <tbody>
                {previa.pendenciasACriar.map((pendencia) => (
                  <tr key={pendencia.cobrancaId}>
                    <td>{pendencia.jogador.nome}</td>
                    <td>{cobranca}</td>
                    <td className="valor">{reais(pendencia.pagoCentavos)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            <p className="pequeno fraco" style={{ marginTop: "8px" }}>
              {T.pendenciasNaoMudam}
            </p>
          </>
        )}
      </section>
      <p className="pequeno fraco">{T.cobrancasMantidas}</p>
    </>
  );
}

function mensagemDoResultado(substituicao: boolean, resultado: ListaConfirmada): EstadoDeJogos {
  if (!substituicao) {
    return { mensagem: T.listaGravada(resultado.cobrancasCriadas, resultado.cobrancasIsentas) };
  }
  return {
    mensagem: T.listaSubstituida(
      resultado.cobrancasCriadas,
      resultado.cobrancasDispensadas,
      resultado.pendenciasCriadas,
    ),
    verPendencias: resultado.pendenciasCriadas > 0,
  };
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
  const substituicao = previa.modo === "substituicao";
  const [erro, setErro] = useState(false);
  const [descartando, setDescartando] = useState(false);
  const { liberar, dialogo: dialogoDeSaida } = useSaidaDaConferencia(jogoId, true);

  const gravacao = useMutation({
    mutationFn: () =>
      confirmarLista(jogoId, pedidoDaConferencia(conferencia, jogo.versaoAtual?.id ?? null)),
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
      await navegar(`/jogos/${String(jogoId)}`, {
        state: mensagemDoResultado(substituicao, resultado),
      });
    },
    onError: (falha) => {
      if (falha instanceof ErroDaApi && falha.problema.status === 401) return;
      setErro(true);
    },
  });

  const ocupado = gravacao.isPending;

  return (
    <>
      {erro && (
        <div className="msg erro" role="alert">
          {T.erroGravar}
        </div>
      )}
      {substituicao && <FaixaDeSubstituicao />}
      <TituloDoJogo jogo={jogo}>
        <h1>{T.t10Titulo}</h1>
        <p className="sub">
          {substituicao ? T.t10SubSubstituicao(tituloDoJogo(jogo)) : T.t10Sub(tituloDoJogo(jogo))}
        </p>
      </TituloDoJogo>
      <Etapas atual={3} />

      {substituicao ? (
        <CorpoDaSubstituicao jogo={jogo} conferencia={conferencia} previa={previa} />
      ) : (
        <CorpoDoRegistro conferencia={conferencia} previa={previa} />
      )}

      <div className="acoes" role={ocupado ? "status" : undefined}>
        <button
          className="btn"
          type="button"
          disabled={ocupado}
          onClick={() => {
            gravacao.mutate();
          }}
        >
          {ocupado ? T.gravando : substituicao ? T.substituirALista : T.confirmarEGravar}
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
