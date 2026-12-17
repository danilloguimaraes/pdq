// T-17 Conciliação do extrato (UC-10 passos 3 a 11, 15 a 18, E2 a E5, A1 a A7; UC-01 A2; ADR-05, ADR-06, ADR-07;
// protótipo t17-conciliacao.html). Espera a leitura guardada, monta a conferência e pede a prévia (CT-API-38). Nada é
// gravado aqui: as escolhas ficam na memória e no rascunho da aba até T-18.
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { Link, Navigate, useLocation, useNavigate, useParams, useSearchParams } from "react-router";
import { ErroDaApi } from "../../api/cliente.ts";
import {
  CHAVE_EXTRATOS,
  buscarConferencia,
  chaveDaConferencia,
  enderecoDoArquivo,
  lerDeNovo,
  listarExtratos,
  previaDaConciliacao,
  type ConferenciaPronta,
  type EntradaFinalizada,
  type EntradaJaImportada,
  type ExtratoNaLista,
  type PedidoDeConciliacao,
} from "../../api/extratos.ts";
import { CHAVE_JOGADORES, listarJogadores, type JogadorNaLista } from "../../api/jogadores.ts";
import { Dialogo } from "../../componentes/Dialogo.tsx";
import { dataCurta, dataDoMomento } from "../../util/datas.ts";
import { reais } from "../../util/dinheiro.ts";
import { TEXTOS_EXTRATOS as T } from "../t16-extratos/textos.ts";
import {
  apagarRascunho,
  caminhoDoResumo,
  cobrancaComDono,
  entradasADecidir,
  escolhaInicial,
  gravarRascunho,
  idDaEntrada,
  lerRascunho,
  pedidoDasEscolhas,
  valorAtual,
  type EntradaADecidir,
  type Escolhas,
  type EstadoDaConciliacao,
} from "./conferencia.ts";
import { EntradaDoExtrato } from "./EntradaDoExtrato.tsx";
import { useSaidaDaConciliacao } from "./SaidaDaConciliacao.tsx";

const FILTRO_TODOS = { busca: "", situacao: "todos", comBeneficio: false } as const;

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

/** Cabeçalho com o nome do arquivo, a data do envio e o período lido. */
function Cabecalho({
  extrato,
  conferencia,
}: {
  extrato: ExtratoNaLista | undefined;
  conferencia: ConferenciaPronta | null;
}) {
  const periodo = conferencia?.periodo ?? extrato?.periodo ?? null;
  const sub = [
    extrato === undefined ? null : T.enviadoEm(dataDoMomento(extrato.enviadoEm)),
    periodo === null ? null : T.periodoLido(dataCurta(periodo.de), dataCurta(periodo.ate)),
  ].filter((parte) => parte !== null);
  return (
    <>
      <p className="pequeno">
        <Link to="/extratos">{T.extratos}</Link> ›
      </p>
      <div className="cabecalho">
        <div>
          <h1>{T.tituloConciliacao(extrato?.nomeArquivo ?? "")}</h1>
          {sub.length > 0 && <p className="sub">{sub.join(" · ")}</p>}
        </div>
      </div>
    </>
  );
}

function JaImportadas({ entradas }: { entradas: readonly EntradaJaImportada[] }) {
  if (entradas.length === 0) return null;
  return (
    <details className="grupo-recolhivel" style={{ marginTop: "16px" }}>
      <summary>{T.jaImportadas(entradas.length)}</summary>
      <div className="conteudo">
        <p className="fraco pequeno">{T.soLeitura}</p>
        <table>
          <tbody>
            {entradas.map((entrada, i) => (
              <tr key={`${entrada.lida.data}-${String(i)}`}>
                <td>{dataCurta(entrada.lida.data)}</td>
                <td className="mono">{entrada.lida.pagador ?? T.semPagador}</td>
                <td className="valor">{reais(entrada.lida.valorCentavos)}</td>
                <td>
                  <span
                    className={
                      entrada.situacaoGravada === "conciliada"
                        ? "etq sucesso"
                        : entrada.situacaoGravada === "pendente"
                          ? "etq aviso"
                          : "etq"
                    }
                  >
                    {T.situacaoGravada[entrada.situacaoGravada]}
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </details>
  );
}

function TabelaDeFinalizadas({ entradas }: { entradas: readonly EntradaFinalizada[] }) {
  return (
    <table>
      <tbody>
        {entradas.map((entrada) => (
          <tr key={entrada.entradaId}>
            <td>{dataCurta(entrada.corrigida?.data ?? entrada.lida.data)}</td>
            <td className="mono">{entrada.lida.pagador ?? T.semPagador}</td>
            <td className="valor">
              {reais(entrada.corrigida?.valorCentavos ?? entrada.lida.valorCentavos)}
            </td>
            <td>
              <span className={entrada.situacao === "conciliada" ? "etq sucesso" : "etq"}>
                {T.situacaoGravada[entrada.situacao]}
              </span>
            </td>
            <td className="pequeno">
              {entrada.situacao === "conciliada"
                ? [
                    entrada.jogador?.nome,
                    ...entrada.partes.map(
                      (parte) =>
                        `${cobrancaComDono(parte.cobranca)} · ${reais(parte.valorCentavos)}`,
                    ),
                  ]
                    .filter((parte) => parte !== undefined)
                    .join(" · ")
                : (entrada.motivoIgnorada ?? "")}
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}

function Arquivo({ extratoId }: { extratoId: number }) {
  return (
    <details className="grupo-recolhivel" open>
      <summary>{T.arquivoDoExtrato}</summary>
      <div className="conteudo">
        <a href={enderecoDoArquivo(extratoId)} target="_blank" rel="noopener noreferrer">
          {T.abrirArquivo}
        </a>
      </div>
    </details>
  );
}

const MENSAGEM_DO_ITEM: Record<string, (dados: Record<string, unknown>) => string> = {
  soma_acima_da_entrada: (dados) =>
    T.somaAcima(reais(Number(dados.somaCentavos)), reais(Number(dados.valorCentavos))),
  parte_acima_do_saldo: (dados) => T.parteAcima(reais(Number(dados.saldoCentavos))),
  cobranca_nao_aberta: () => T.cobrancaFechada,
  sem_jogador_pagador: () => T.semJogadorPagador,
  sem_partes: () => T.semPartes,
  parte_invalida: () => T.parteInvalida,
  entrada_ja_gravada: () => T.conciliacaoAlterada,
};

interface ErroDaRevisao {
  porEntrada: Map<string, string[]>;
  geral: string | null;
}

function errosDaPrevia(erro: unknown): ErroDaRevisao {
  const porEntrada = new Map<string, string[]>();
  if (!(erro instanceof ErroDaApi)) return { porEntrada, geral: T.falhaRevisar };
  const { problema } = erro;
  if (problema.status === 422 && problema.itens !== undefined && problema.itens.length > 0) {
    for (const item of problema.itens) {
      const mensagem = MENSAGEM_DO_ITEM[item.codigo]?.(item.dados ?? {}) ?? T.falhaRevisar;
      const atuais = porEntrada.get(item.ref) ?? [];
      if (!atuais.includes(mensagem)) porEntrada.set(item.ref, [...atuais, mensagem]);
    }
    return { porEntrada, geral: null };
  }
  if (problema.status === 409) return { porEntrada, geral: T.conciliacaoAlterada };
  if (problema.status === 400) return { porEntrada, geral: T.dadoInvalido };
  return { porEntrada, geral: T.falhaRevisar };
}

function Conferencia({
  extratoId,
  somentePendentes,
  conferencia,
}: {
  extratoId: number;
  somentePendentes: boolean;
  conferencia: ConferenciaPronta;
}) {
  const navegar = useNavigate();
  const local = useLocation();
  const estado = local.state as EstadoDaConciliacao | null;
  const entradas = useMemo(() => entradasADecidir(conferencia), [conferencia]);
  const somenteLeitura = entradas.length === 0;

  const [rascunho] = useState(() => (somenteLeitura ? null : lerRascunho(extratoId)));
  const [escolhas, setEscolhas] = useState<Escolhas>(() => {
    const iniciais: Escolhas = {};
    for (const entrada of entradas) {
      iniciais[entrada.ref] = rascunho?.escolhas[entrada.ref] ?? escolhaInicial(entrada);
    }
    return iniciais;
  });
  const [restaurado] = useState(rascunho !== null && estado?.continuar !== true);
  const [erroDaRevisao, setErroDaRevisao] = useState<ErroDaRevisao | null>(null);
  const [descartando, setDescartando] = useState(false);
  const alerta = useRef<HTMLDivElement>(null);

  const { liberar, dialogo: dialogoDeSaida } = useSaidaDaConciliacao(extratoId, !somenteLeitura);

  const jogadores = useQuery({
    queryKey: [...CHAVE_JOGADORES, FILTRO_TODOS],
    queryFn: () => listarJogadores(FILTRO_TODOS),
    enabled: !somenteLeitura,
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
    if (!somenteLeitura) gravarRascunho(extratoId, { escolhas });
  }, [escolhas, extratoId, somenteLeitura]);

  const previa = useMutation({
    mutationFn: (pedido: PedidoDeConciliacao) => previaDaConciliacao(extratoId, pedido),
  });

  async function revisar(): Promise<void> {
    setErroDaRevisao(null);
    const pedido = pedidoDasEscolhas(entradas, escolhas);
    try {
      const resultado = await previa.mutateAsync(pedido);
      const resumo = entradas.map((entrada) => {
        const escolha = escolhas[entrada.ref] ?? escolhaInicial(entrada);
        const motivo = escolha.motivo.trim();
        return {
          ref: entrada.ref,
          rotulo: `${dataCurta(entrada.lida.data)} · ${entrada.lida.pagador ?? T.semPagador}`,
          valorCentavos: valorAtual(entrada, escolha),
          decisao: escolha.decisao,
          motivo: motivo === "" ? null : motivo,
        };
      });
      const proximo: EstadoDaConciliacao = {
        previa: resultado,
        pedido,
        somentePendentes,
        entradas: resumo,
      };
      await navegar(caminhoDoResumo(extratoId), { state: proximo });
    } catch (erro) {
      if (erro instanceof ErroDaApi && erro.problema.status === 401) return;
      setErroDaRevisao(errosDaPrevia(erro));
      window.setTimeout(() => alerta.current?.focus(), 0);
    }
  }

  async function descartar(): Promise<void> {
    setDescartando(false);
    liberar();
    apagarRascunho(extratoId);
    await navegar("/extratos");
  }

  function mudar(entrada: EntradaADecidir, escolha: Escolhas[string]): void {
    setErroDaRevisao(null);
    setEscolhas((atuais) => ({ ...atuais, [entrada.ref]: escolha }));
  }

  const decididas = entradas.map((entrada) => escolhas[entrada.ref] ?? escolhaInicial(entrada));
  const aConciliar = decididas.filter((escolha) => escolha.decisao === "conciliar").length;
  const ignoradas = decididas.filter((escolha) => escolha.decisao === "ignorar").length;
  const pendentes = decididas.filter((escolha) => escolha.decisao === "pendente").length;
  const comErro = entradas.filter(
    (entrada) => (erroDaRevisao?.porEntrada.get(entrada.ref)?.length ?? 0) > 0,
  );

  let corpo: ReactNode;
  if (conferencia.semCredito) {
    corpo = (
      <div className="vazio">
        <p>{T.semCredito}</p>
        <Link className="btn sec" to="/extratos">
          {T.voltarAExtratos}
        </Link>
      </div>
    );
  } else if (somenteLeitura) {
    corpo = (
      <>
        {conferencia.finalizadas.length === 0 ? (
          <div className="vazio">
            <p>{T.nadaNovo}</p>
          </div>
        ) : (
          <section className="cartao">
            <h2>{T.entradasDoExtrato}</h2>
            <TabelaDeFinalizadas entradas={conferencia.finalizadas} />
          </section>
        )}
        <JaImportadas entradas={conferencia.jaImportadas} />
        <p style={{ marginTop: "16px" }}>
          <Link className="btn sec" to="/extratos">
            {T.voltarAExtratos}
          </Link>
        </p>
      </>
    );
  } else {
    corpo = (
      <div className="colunas">
        <div className="fixa">
          <Arquivo extratoId={extratoId} />
        </div>
        <div>
          <div className="contador-barra" role="status" aria-live="polite">
            {T.contador(
              entradas.length,
              aConciliar,
              ignoradas,
              pendentes,
              conferencia.jaImportadas.length,
            )}
          </div>
          {entradas.map((entrada) => (
            <EntradaDoExtrato
              key={entrada.ref}
              entrada={entrada}
              escolha={escolhas[entrada.ref] ?? escolhaInicial(entrada)}
              jogadores={listaDeJogadores}
              jogadoresPorId={jogadoresPorId}
              erros={erroDaRevisao?.porEntrada.get(entrada.ref) ?? []}
              aoMudar={(escolha) => {
                mudar(entrada, escolha);
              }}
            />
          ))}
          {somentePendentes && conferencia.finalizadas.length > 0 && (
            <details className="grupo-recolhivel" style={{ marginTop: "16px" }}>
              <summary>{T.conciliadasEIgnoradas(conferencia.finalizadas.length)}</summary>
              <div className="conteudo">
                <p className="fraco pequeno">{T.soLeitura}</p>
                <TabelaDeFinalizadas entradas={conferencia.finalizadas} />
              </div>
            </details>
          )}
          <JaImportadas entradas={conferencia.jaImportadas} />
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
              {previa.isPending ? T.revisando : T.revisarEConfirmar}
            </button>
            <button
              className="btn perigo-sec"
              type="button"
              onClick={() => {
                setDescartando(true);
              }}
            >
              {T.descartarConferencia}
            </button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <>
      {restaurado && !somenteLeitura && (
        <div className="msg info" role="status" aria-live="polite">
          {T.rascunhoRestaurado}
        </div>
      )}
      {erroDaRevisao !== null && (comErro.length > 0 || erroDaRevisao.geral !== null) && (
        <div className="msg erro" role="alert" tabIndex={-1} ref={alerta}>
          {comErro.length > 0 ? (
            <>
              <p>{T.entradasACorrigir(comErro.length)}</p>
              <ul>
                {comErro.map((entrada) => (
                  <li key={entrada.ref}>
                    <a
                      href={`#${idDaEntrada(entrada.ref)}`}
                      onClick={(evento) => {
                        evento.preventDefault();
                        document.getElementById(idDaEntrada(entrada.ref))?.focus();
                      }}
                    >
                      {dataCurta(entrada.lida.data)} · {entrada.lida.pagador ?? T.semPagador} ·{" "}
                      {reais(entrada.lida.valorCentavos)}
                    </a>
                  </li>
                ))}
              </ul>
            </>
          ) : (
            erroDaRevisao.geral
          )}
        </div>
      )}
      {corpo}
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

function Conciliacao({
  extratoId,
  somentePendentes,
}: {
  extratoId: number;
  somentePendentes: boolean;
}) {
  const clienteDeConsultas = useQueryClient();
  const extratos = useQuery({ queryKey: CHAVE_EXTRATOS, queryFn: listarExtratos });
  const extrato = extratos.data?.find((outro) => outro.id === extratoId);
  const consulta = useQuery({
    queryKey: chaveDaConferencia(extratoId, somentePendentes),
    queryFn: () => buscarConferencia(extratoId, somentePendentes),
    gcTime: 0,
    refetchOnWindowFocus: false,
    refetchInterval: (atual) => (atual.state.data?.situacao === "lendo" ? 2000 : false),
  });
  const leitura = useMutation({ mutationFn: () => lerDeNovo(extratoId) });

  async function lerArquivoDeNovo(): Promise<void> {
    try {
      await leitura.mutateAsync();
    } catch (erro) {
      if (erro instanceof ErroDaApi && erro.problema.status === 401) return;
    }
    void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_EXTRATOS });
    await consulta.refetch();
  }

  const dados = consulta.data;
  if (consulta.isError) {
    if (consulta.error instanceof ErroDaApi && consulta.error.problema.status === 404) {
      return <Navigate to="/extratos" replace />;
    }
  }
  return (
    <>
      <Cabecalho extrato={extrato} conferencia={dados?.situacao === "pronta" ? dados : null} />
      {consulta.isPending && <p className="fraco">{T.carregando}</p>}
      {consulta.isError && (
        <div className="msg erro" role="alert">
          {T.falhaConferencia}
        </div>
      )}
      {dados?.situacao === "lendo" && (
        <section aria-busy="true">
          <div className="progresso" role="status" aria-live="polite">
            <div className="topo">
              <span>{T.lendo}</span>
              <Cronometro />
            </div>
            <div className="barra" />
            <p style={{ marginTop: "16px" }} className="fraco pequeno">
              {T.lendoAjuda}
            </p>
          </div>
        </section>
      )}
      {dados?.situacao === "leitura_falhou" && (
        <div className="msg erro" role="alert">
          <p>{T.falhaLeitura}</p>
          <button
            className="btn sec peq"
            type="button"
            disabled={leitura.isPending}
            onClick={() => {
              void lerArquivoDeNovo();
            }}
          >
            {T.lerDeNovo}
          </button>
        </div>
      )}
      {dados?.situacao === "pronta" && (
        <Conferencia
          extratoId={extratoId}
          somentePendentes={somentePendentes}
          conferencia={dados}
        />
      )}
    </>
  );
}

export function TelaConciliacao() {
  const parametros = useParams();
  const [busca] = useSearchParams();
  const extratoId = Number(parametros.id);
  const somentePendentes = busca.get("pendentes") === "1";
  if (!Number.isInteger(extratoId) || extratoId <= 0) return <Navigate to="/extratos" replace />;
  return (
    <Conciliacao
      key={`${String(extratoId)}-${String(somentePendentes)}`}
      extratoId={extratoId}
      somentePendentes={somentePendentes}
    />
  );
}
