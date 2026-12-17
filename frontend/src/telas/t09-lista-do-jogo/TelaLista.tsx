// T-09 Lista do jogo (UC-05 passos 1 a 16, E1 a E6, A1 a A7; UC-06 passos 2 e 3; UC-01 A2; protótipo
// t09-lista.html). Etapas Colar,
// Estruturando e Conferência. Nada é gravado aqui: a conferência fica na memória e no rascunho da aba até T-10.
import { useMutation, useQuery } from "@tanstack/react-query";
import { useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router";
import { ErroDaApi } from "../../api/cliente.ts";
import { CHAVE_JOGADORES, listarJogadores, type JogadorNaLista } from "../../api/jogadores.ts";
import type { JogoCompleto } from "../../api/jogos.ts";
import {
  classificarNomes,
  estruturarLista,
  previaDaLista,
  type PedidoDeLista,
  type Secao,
} from "../../api/lista.ts";
import { Dialogo } from "../../componentes/Dialogo.tsx";
import { dataCurta } from "../../util/datas.ts";
import { chaveDeNome } from "../../util/textos.ts";
import { TEXTOS_JOGOS } from "../d04-abrir-jogo/textos.ts";
import {
  apagarRascunho,
  caminhoDoResumo,
  errosDaConferencia,
  gravarRascunho,
  idDoItem,
  inserirNaSecao,
  itemClassificado,
  itemDaEstruturacao,
  itensDaSecao,
  lerRascunho,
  moverParaSecao,
  NOME_DA_SECAO,
  nomeDoItem,
  novaChave,
  pedidoDaConferencia,
  resolvido,
  SECOES,
  situacaoDaSecao,
  temErros,
  type Conferencia,
  type EstadoDaLista,
  type ItemDaConferencia,
} from "./conferencia.ts";
import { EdicaoDoItem, ItemDaLista, type DadosDoItem } from "./ItemDaLista.tsx";
import { tituloDoJogo, useJogoDaLista } from "./jogoDaLista.ts";
import { useSaidaDaConferencia } from "./SaidaDaConferencia.tsx";
import { TEXTOS_LISTA as T } from "./textos.ts";

type Etapa = "colar" | "estruturando" | "conferencia";
type ErroDoColar = "vazio" | "falha" | "nenhum" | null;

const FILTRO_TODOS = { busca: "", situacao: "todos", comBeneficio: false } as const;

export function Etapas({ atual }: { atual: 0 | 1 | 2 | 3 }) {
  const etapas = [T.etapaColar, T.etapaEstruturando, T.etapaConferencia, T.etapaResumo];
  return (
    <ol className="etapas" aria-label={T.etapas}>
      {etapas.map((etapa, i) => (
        <li
          key={etapa}
          className={i < atual ? "feita" : undefined}
          aria-current={i === atual ? "step" : undefined}
        >
          {etapa}
        </li>
      ))}
    </ol>
  );
}

/** Faixa fixa de UC-06 em T-09 e T-10: a nova versão só substitui a atual na confirmação. */
export function FaixaDeSubstituicao() {
  return (
    <div className="msg aviso faixa-fixa" role="note">
      {T.faixaDeSubstituicao}
    </div>
  );
}

/** Cabeçalho de T-09 e T-10 com data e local do jogo e a etiqueta "Partida avulsa" (RN-14). */
export function TituloDoJogo({ jogo, children }: { jogo: JogoCompleto; children: ReactNode }) {
  return (
    <>
      <p className="pequeno">
        <Link to="/jogos">{T.jogos}</Link> ›{" "}
        <Link to={`/jogos/${String(jogo.id)}`}>{tituloDoJogo(jogo)}</Link> ›
      </p>
      <div className="cabecalho">
        <div>{children}</div>
      </div>
    </>
  );
}

function Cronometro() {
  const [segundos, setSegundos] = useState(0);
  useEffect(() => {
    const inicio = Date.now();
    const intervalo = window.setInterval(() => {
      setSegundos(Math.floor((Date.now() - inicio) / 1000));
    }, 1000);
    return () => {
      window.clearInterval(intervalo);
    };
  }, []);
  const texto = `${String(Math.floor(segundos / 60))}:${String(segundos % 60).padStart(2, "0")}`;
  return (
    <span className="tempo" aria-label={T.tempoDecorrido}>
      {texto}
    </span>
  );
}

function Contador({ itens }: { itens: readonly ItemDaConferencia[] }) {
  const reconhecidos = itens.filter((item) => item.classificacao === "reconhecido").length;
  const duvidas = itens.filter((item) => item.classificacao === "duvida").length;
  const novos = itens.filter((item) => item.classificacao === "novo").length;
  const semResolver = itens.filter((item) => !resolvido(item)).length;
  return (
    <div className="contador-barra" role="status" aria-live="polite">
      <span className="etq sucesso">{T.reconhecidos(reconhecidos)}</span>
      <span className="etq aviso">{T.emDuvida(duvidas)}</span>
      <span className="etq info">{T.novos(novos)}</span>
      <strong>{T.semResolver(semResolver)}</strong>
    </div>
  );
}

function LinkDoItem({ item }: { item: ItemDaConferencia }) {
  return (
    <a
      href={`#${idDoItem(item)}`}
      onClick={(evento) => {
        evento.preventDefault();
        document.getElementById(idDoItem(item))?.focus();
      }}
    >
      {nomeDoItem(item)}
    </a>
  );
}

/** Erro do servidor na revisão (E6 e recusas de CT-API-20). */
function mensagemDaPrevia(erro: unknown): ReactNode {
  if (!(erro instanceof ErroDaApi)) return T.falhaRevisar;
  const { codigo } = erro.problema;
  if (codigo === "sem_valor_avulso") {
    const data = typeof erro.problema.data === "string" ? dataCurta(erro.problema.data) : "";
    return (
      <>
        {T.semValorAvulsoAntes(data)}
        <Link to="/configuracoes/valores">{T.linkValores}</Link>.
      </>
    );
  }
  if (codigo === "valor_com_beneficio_zerado") {
    const jogador = erro.problema.jogador as { nome?: string } | undefined;
    return T.valorZerado(jogador?.nome ?? "");
  }
  if (codigo === "lista_alterada") return T.listaAlterada;
  if (codigo === "jogo_nao_aceita_lista") return T.jogoNaoAceitaLista;
  return T.falhaRevisar;
}

function Lista({ jogo }: { jogo: JogoCompleto }) {
  const navegar = useNavigate();
  const local = useLocation();
  const estado = local.state as EstadoDaLista | null;
  const jogoId = jogo.id;
  const substituicao = jogo.versaoAtual !== null;

  const [inicial] = useState(() => lerRascunho(jogoId));
  const [etapa, setEtapa] = useState<Etapa>(inicial === null ? "colar" : "conferencia");
  const [texto, setTexto] = useState(inicial?.conferencia.texto ?? "");
  const [erroDoColar, setErroDoColar] = useState<ErroDoColar>(null);
  const [falhou, setFalhou] = useState(false);
  const [conferencia, setConferencia] = useState<Conferencia | null>(inicial?.conferencia ?? null);
  const [restaurado] = useState(inicial !== null && estado?.continuar !== true);
  const [textoEditavel, setTextoEditavel] = useState(false);
  const [textoEditado, setTextoEditado] = useState(inicial?.conferencia.texto ?? "");
  const [tentouRevisar, setTentouRevisar] = useState(false);
  const [erroDaRevisao, setErroDaRevisao] = useState<ReactNode>(null);
  const [dialogo, setDialogo] = useState<"descartar" | "estruturarDeNovo" | null>(null);
  const [adicionando, setAdicionando] = useState<Secao | null>(null);
  const cancelamento = useRef<AbortController | null>(null);
  const alertaDaRevisao = useRef<HTMLDivElement>(null);

  const { liberar, dialogo: dialogoDeSaida } = useSaidaDaConferencia(jogoId, conferencia !== null);

  const jogadores = useQuery({
    queryKey: [...CHAVE_JOGADORES, FILTRO_TODOS],
    queryFn: () => listarJogadores(FILTRO_TODOS),
    enabled: conferencia !== null,
  });
  const listaDeJogadores: readonly JogadorNaLista[] = jogadores.data ?? [];
  const jogadoresPorId = useMemo(
    () =>
      jogadores.data === undefined
        ? null
        : new Map(jogadores.data.map((jogador) => [jogador.id, jogador] as const)),
    [jogadores.data],
  );

  useEffect(() => {
    if (conferencia !== null) {
      gravarRascunho(jogoId, { conferencia });
    }
  }, [conferencia, jogoId]);

  const estruturacao = useMutation({
    mutationFn: ({ conteudo, sinal }: { conteudo: string; sinal: AbortSignal }) =>
      estruturarLista(jogoId, conteudo, sinal),
  });

  const previa = useMutation({
    mutationFn: (pedido: PedidoDeLista) => previaDaLista(jogoId, pedido),
  });

  async function estruturar(conteudo: string): Promise<void> {
    if (conteudo.trim() === "") {
      setErroDoColar("vazio");
      return;
    }
    const controle = new AbortController();
    cancelamento.current = controle;
    setTexto(conteudo);
    setErroDoColar(null);
    setEtapa("estruturando");
    try {
      const resposta = await estruturacao.mutateAsync({ conteudo, sinal: controle.signal });
      if (controle.signal.aborted) return;
      setConferencia({ texto: conteudo, itens: resposta.itens.map(itemDaEstruturacao) });
      setTextoEditado(conteudo);
      setTextoEditavel(false);
      setTentouRevisar(false);
      setErroDaRevisao(null);
      setFalhou(false);
      setEtapa("conferencia");
    } catch (erro) {
      if (controle.signal.aborted) return;
      setEtapa("colar");
      if (erro instanceof ErroDaApi && erro.problema.codigo === "nenhum_nome") {
        setErroDoColar("nenhum");
      } else if (erro instanceof ErroDaApi && erro.problema.codigo === "texto_vazio") {
        setErroDoColar("vazio");
      } else {
        setErroDoColar("falha");
        setFalhou(true);
      }
    } finally {
      if (cancelamento.current === controle) cancelamento.current = null;
    }
  }

  function cancelarEstruturacao(): void {
    cancelamento.current?.abort();
    cancelamento.current = null;
    setEtapa("colar");
  }

  function estruturarDeNovo(): void {
    setDialogo(null);
    setConferencia(null);
    apagarRascunho(jogoId);
    void estruturar(textoEditado);
  }

  function mudarItens(mudar: (itens: ItemDaConferencia[]) => ItemDaConferencia[]): void {
    setErroDaRevisao(null);
    setConferencia((atual) => (atual === null ? atual : { ...atual, itens: mudar(atual.itens) }));
  }

  function mudarItem(alterado: ItemDaConferencia): void {
    mudarItens((itens) => itens.map((item) => (item.chave === alterado.chave ? alterado : item)));
  }

  function jogarNaLinha(chave: string): void {
    mudarItens((itens) =>
      moverParaSecao(itens, chave, (item) => ({
        ...item,
        secao: "linha",
        situacao: "presente",
        movidoDaReserva: true,
      })),
    );
  }

  async function editarItem(item: ItemDaConferencia, dados: DadosDoItem): Promise<void> {
    const situacao = situacaoDaSecao(dados.secao, item.situacao);
    let alterado: ItemDaConferencia = {
      ...item,
      ...dados,
      situacao,
      movidoDaReserva: dados.secao === item.secao ? item.movidoDaReserva : false,
    };
    if (chaveDeNome(dados.nomeComoEscrito) !== chaveDeNome(item.nomeComoEscrito)) {
      const [classificado] = await classificarNomes([dados.nomeComoEscrito]);
      if (classificado === undefined) throw new Error("sem classificação");
      alterado = itemClassificado({ ...alterado }, classificado);
    }
    mudarItens((itens) => moverParaSecao(itens, item.chave, () => alterado));
  }

  async function adicionarItem(dados: DadosDoItem): Promise<void> {
    const [classificado] = await classificarNomes([dados.nomeComoEscrito]);
    if (classificado === undefined) throw new Error("sem classificação");
    const novo = itemClassificado(
      {
        chave: novaChave(),
        secao: dados.secao,
        numero: dados.numero,
        nomeComoEscrito: dados.nomeComoEscrito,
        anotacao: dados.anotacao,
        situacao: dados.secao === "reserva" ? "reserva" : "presente",
      },
      classificado,
    );
    mudarItens((itens) => inserirNaSecao(itens, novo));
    setAdicionando(null);
  }

  async function revisar(): Promise<void> {
    if (conferencia === null) return;
    setTentouRevisar(true);
    setErroDaRevisao(null);
    if (temErros(errosDaConferencia(conferencia.itens))) {
      window.setTimeout(() => alertaDaRevisao.current?.focus(), 0);
      return;
    }
    try {
      const resultado = await previa.mutateAsync(
        pedidoDaConferencia(conferencia, jogo.versaoAtual?.id ?? null),
      );
      const proximo: EstadoDaLista = { previa: resultado };
      await navegar(caminhoDoResumo(jogoId), { state: proximo });
    } catch (erro) {
      if (erro instanceof ErroDaApi && erro.problema.status === 401) return;
      setErroDaRevisao(mensagemDaPrevia(erro));
      window.setTimeout(() => alertaDaRevisao.current?.focus(), 0);
    }
  }

  async function descartar(): Promise<void> {
    setDialogo(null);
    liberar();
    apagarRascunho(jogoId);
    await navegar(`/jogos/${String(jogoId)}`);
  }

  const erros = conferencia === null ? null : errosDaConferencia(conferencia.itens);
  const mostrarErros = tentouRevisar && erros !== null && temErros(erros);

  return (
    <>
      <TituloDoJogo jogo={jogo}>
        <h1>
          {T.titulo(tituloDoJogo(jogo))}
          {jogo.partidaAvulsa && (
            <>
              {" "}
              <span className="etq aviso">{TEXTOS_JOGOS.etiquetaPartidaAvulsa}</span>
            </>
          )}
        </h1>
        <p className="sub">{T.sub}</p>
      </TituloDoJogo>

      {substituicao && <FaixaDeSubstituicao />}

      {restaurado && etapa === "conferencia" && (
        <div className="msg info" role="status" aria-live="polite">
          {T.rascunhoRestaurado}
        </div>
      )}

      {etapa === "colar" && (
        <section>
          <Etapas atual={0} />
          {erroDoColar === "falha" && (
            <div className="msg erro" role="alert">
              {T.falhaServico}
            </div>
          )}
          {erroDoColar === "nenhum" && (
            <div className="msg erro" role="alert">
              {T.nenhumNome}
            </div>
          )}
          <form
            className="cartao"
            noValidate
            onSubmit={(evento) => {
              evento.preventDefault();
              void estruturar(texto);
            }}
          >
            <div className={erroDoColar === "vazio" ? "campo erro" : "campo"}>
              <label htmlFor="texto-da-lista">{T.textoDaLista}</label>
              <textarea
                id="texto-da-lista"
                value={texto}
                placeholder={T.dica}
                aria-invalid={erroDoColar === "vazio"}
                aria-describedby={
                  erroDoColar === "vazio" ? "texto-da-lista-erro" : "texto-da-lista-ajuda"
                }
                style={{ minHeight: "240px" }}
                onChange={(evento) => {
                  setTexto(evento.target.value);
                }}
              />
              {erroDoColar === "vazio" ? (
                <span className="msg-campo" id="texto-da-lista-erro" role="alert">
                  {T.textoVazio}
                </span>
              ) : (
                <span className="ajuda" id="texto-da-lista-ajuda">
                  {T.ajuda}
                </span>
              )}
            </div>
            <div className="acoes">
              <button className="btn" type="submit">
                {falhou ? T.tentarDeNovo : T.estruturar}
              </button>
              <Link className="btn link" to={`/jogos/${String(jogoId)}`}>
                {T.voltarAoJogo}
              </Link>
            </div>
          </form>
        </section>
      )}

      {etapa === "estruturando" && (
        <section aria-busy="true">
          <Etapas atual={1} />
          <div className="colunas">
            <div className="fixa">
              <label className="rotulo" htmlFor="texto-estruturando">
                {T.textoDaLista}
              </label>
              <textarea id="texto-estruturando" readOnly value={texto} />
            </div>
            <div className="progresso" role="status" aria-live="polite">
              <div className="topo">
                <span>{T.estruturando}</span>
                <Cronometro />
              </div>
              <div className="barra" />
              <p style={{ marginTop: "16px" }}>
                <button className="btn sec" type="button" onClick={cancelarEstruturacao}>
                  {T.cancelar}
                </button>
              </p>
            </div>
          </div>
        </section>
      )}

      {etapa === "conferencia" && conferencia !== null && erros !== null && (
        <section>
          <Etapas atual={2} />
          {(mostrarErros || erroDaRevisao !== null) && (
            <div className="msg erro" role="alert" tabIndex={-1} ref={alertaDaRevisao}>
              {mostrarErros && erros.semJogador.length > 0 && (
                <>
                  <p>{T.itensSemResolver(erros.semJogador.length)}</p>
                  <ul>
                    {erros.semJogador.map((item) => (
                      <li key={item.chave}>
                        <LinkDoItem item={item} />
                      </li>
                    ))}
                  </ul>
                </>
              )}
              {mostrarErros &&
                erros.repetidos.map((repetido) => (
                  <div key={repetido.jogador}>
                    <p>{T.jogadorRepetido(repetido.jogador)}</p>
                    <ul>
                      {repetido.itens.map((item) => (
                        <li key={item.chave}>
                          <LinkDoItem item={item} />
                        </li>
                      ))}
                    </ul>
                  </div>
                ))}
              {!mostrarErros && erroDaRevisao}
            </div>
          )}
          <div className="colunas">
            <div className="fixa">
              <label className="rotulo" htmlFor="texto-colado">
                {T.textoColado}
              </label>
              <textarea
                id="texto-colado"
                readOnly={!textoEditavel}
                value={textoEditavel ? textoEditado : conferencia.texto}
                style={{ minHeight: "520px" }}
                onChange={(evento) => {
                  setTextoEditado(evento.target.value);
                }}
              />
              <p style={{ marginTop: "8px" }}>
                {textoEditavel ? (
                  <button
                    className="btn sec peq"
                    type="button"
                    onClick={() => {
                      setDialogo("estruturarDeNovo");
                    }}
                  >
                    {T.estruturarDeNovo}
                  </button>
                ) : (
                  <button
                    className="btn sec peq"
                    type="button"
                    onClick={() => {
                      setTextoEditado(conferencia.texto);
                      setTextoEditavel(true);
                    }}
                  >
                    {T.editarTexto}
                  </button>
                )}
              </p>
            </div>

            <div>
              <Contador itens={conferencia.itens} />
              {SECOES.map((secao) => {
                const daSecao = itensDaSecao(conferencia.itens, secao);
                const idTitulo = `secao-${secao}`;
                return (
                  <section className="secao-lista" aria-labelledby={idTitulo} key={secao}>
                    <h3 id={idTitulo}>
                      {NOME_DA_SECAO[secao]}{" "}
                      <span className="fraco pequeno">{T.itens(daSecao.length)}</span>
                    </h3>
                    {daSecao.map((item) => (
                      <ItemDaLista
                        key={item.chave}
                        item={item}
                        jogadores={listaDeJogadores}
                        jogadoresPorId={jogadoresPorId}
                        erros={mostrarErros ? (erros.porItem.get(item.chave) ?? []) : []}
                        aoMudar={mudarItem}
                        aoJogarNaLinha={() => {
                          jogarNaLinha(item.chave);
                        }}
                        aoRemover={() => {
                          mudarItens((itens) =>
                            itens.filter((outro) => outro.chave !== item.chave),
                          );
                        }}
                        aoEditar={(dados) => editarItem(item, dados)}
                      />
                    ))}
                    {adicionando === secao ? (
                      <EdicaoDoItem
                        inicial={{ secao, numero: null, nomeComoEscrito: "", anotacao: null }}
                        comSecao={false}
                        aoAplicar={adicionarItem}
                        aoCancelar={() => {
                          setAdicionando(null);
                        }}
                      />
                    ) : (
                      <button
                        className="btn link peq"
                        type="button"
                        onClick={() => {
                          setAdicionando(secao);
                        }}
                      >
                        {T.adicionarItem}
                      </button>
                    )}
                  </section>
                );
              })}
              <div className="acoes">
                <button
                  className="btn"
                  type="button"
                  aria-busy={previa.isPending}
                  disabled={previa.isPending}
                  onClick={() => {
                    void revisar();
                  }}
                >
                  {T.revisarEConfirmar}
                </button>
                <button
                  className="btn perigo-sec"
                  type="button"
                  onClick={() => {
                    setDialogo("descartar");
                  }}
                >
                  {T.descartarConferencia}
                </button>
              </div>
            </div>
          </div>
        </section>
      )}

      {dialogo === "estruturarDeNovo" && (
        <Dialogo
          titulo={T.tituloEstruturarDeNovo}
          texto={T.perguntaEstruturarDeNovo}
          cancelar={T.cancelar}
          confirmar={T.estruturarDeNovo}
          aoCancelar={() => {
            setDialogo(null);
          }}
          aoConfirmar={estruturarDeNovo}
        />
      )}
      {dialogo === "descartar" && (
        <DialogoDeDescarte
          aoCancelar={() => {
            setDialogo(null);
          }}
          aoDescartar={() => {
            void descartar();
          }}
        />
      )}
      {dialogoDeSaida}
    </>
  );
}

/** Confirmação de A6, a mesma em T-09 e T-10. */
export function DialogoDeDescarte({
  aoCancelar,
  aoDescartar,
  cancelar = T.continuarConferindo,
}: {
  aoCancelar: () => void;
  aoDescartar: () => void;
  cancelar?: string;
}) {
  return (
    <Dialogo
      titulo={T.tituloDescartar}
      texto={T.perguntaDescartar}
      cancelar={cancelar}
      confirmar={T.descartar}
      perigo
      aoCancelar={aoCancelar}
      aoConfirmar={aoDescartar}
    />
  );
}

export function TelaLista() {
  const { jogoId, consulta } = useJogoDaLista();
  if (!Number.isInteger(jogoId) || jogoId <= 0) return <Navigate to="/jogos" replace />;
  if (consulta.isPending) return <p className="fraco">{T.carregando}</p>;
  if (consulta.isError) {
    return (
      <div className="msg erro" role="alert">
        {T.falhaCarregar}
      </div>
    );
  }
  if (consulta.data.origem !== "sistema") {
    return <Navigate to={`/jogos/${String(jogoId)}`} replace />;
  }
  return <Lista key={jogoId} jogo={consulta.data} />;
}
