// D-03 Resolver pendência (UC-13 passos 3 a 9, A3, A4, E1 a E4; protótipo d03-resolver-pendencia.html). Manter,
// dispensar ou mover os pagamentos para cobranças abertas (CT-API-32), sobre o estado atual da cobrança (RN-73).
// Com a cobrança já dispensada, "Dispensar" não aparece e "Mover" não pede motivo (RN-74, INV-38, P-32).
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useId, useRef, useState, type KeyboardEvent } from "react";
import { ErroDaApi } from "../../api/cliente.ts";
import { buscarEmAberto, CHAVE_COBRANCAS, chaveEmAberto } from "../../api/cobrancas.ts";
import {
  CHAVE_PENDENCIAS,
  resolverPendencia,
  type DecisaoDaPendencia,
  type DispensaDaCobranca,
  type Pendencia,
} from "../../api/pendencias.ts";
import { useSessao } from "../../app/sessao.ts";
import { dataCurta } from "../../util/datas.ts";
import { reais } from "../../util/dinheiro.ts";
import { chaveDeNome } from "../../util/textos.ts";
import { mesDaReferencia, textoDoJogo } from "../t13-cobrancas/referencia.ts";
import { TEXTOS_COBRANCAS } from "../t13-cobrancas/textos.ts";
import { centavosDoTexto } from "../t11-valores/valor.ts";
import { textoDoJogoDaPendencia, textoDoPagamento } from "./formato.ts";
import { destinosDoMovimento, type DestinoComLinha } from "./movimento.ts";
import { TEXTOS_PENDENCIAS as T } from "./textos.ts";

const LIMITE_DE_OPCOES = 8;

/** Cobrança aberta que pode receber uma parte. */
interface Candidato {
  id: number;
  jogadorId: number;
  descricao: string;
  saldoCentavos: number;
}

interface ParteNaTela extends Candidato {
  texto: string;
  erro: string | null;
}

interface Propriedades {
  pendencia: Pendencia;
  aoCancelar: () => void;
  aoResolver: () => void;
}

function useCandidatos(origemId: number): Candidato[] | undefined {
  const consulta = useQuery({
    queryKey: chaveEmAberto(null),
    queryFn: () => buscarEmAberto(null),
    gcTime: 0,
  });
  return consulta.data?.grupos.flatMap((grupo) =>
    grupo.cobrancas
      .filter((c) => c.id !== origemId)
      .map((c) => ({
        id: c.id,
        jogadorId: grupo.jogador.id,
        descricao: [
          grupo.jogador.nome,
          TEXTOS_COBRANCAS.tipos[c.tipo],
          c.referencia.jogo === undefined
            ? mesDaReferencia(c.referencia)
            : textoDoJogo(c.referencia.jogo),
        ].join(" · "),
        saldoCentavos: c.saldoCentavos,
      })),
  );
}

function mensagemDaParte(
  codigo: string,
  dados: Record<string, unknown> | undefined,
): string | null {
  switch (codigo) {
    case "parte_invalida":
      return T.d03ParteInvalida;
    case "parte_acima_do_saldo":
      return T.d03ParteAcima(reais(Number(dados?.saldoCentavos ?? 0)));
    case "destino_nao_aberto":
    case "destino_inexistente":
      return T.d03CobrancaFechada;
    default:
      return null;
  }
}

export function DialogoResolver({ pendencia, aoCancelar, aoResolver }: Propriedades) {
  const id = useId();
  const clienteDeConsultas = useQueryClient();
  const sessao = useSessao();
  const candidatos = useCandidatos(pendencia.cobranca.id);
  const [escolha, setEscolha] = useState<DecisaoDaPendencia | null>(null);
  const [motivo, setMotivo] = useState("");
  const [erroMotivo, setErroMotivo] = useState<string | null>(null);
  const [motivoMover, setMotivoMover] = useState(() =>
    T.d03MotivoPadrao(sessao.data === undefined ? "" : dataCurta(sessao.data.hoje)),
  );
  const [erroMotivoMover, setErroMotivoMover] = useState<string | null>(null);
  const [partes, setPartes] = useState<ParteNaTela[]>([]);
  const [busca, setBusca] = useState("");
  const [falha, setFalha] = useState(false);
  const [dispensaRecusada, setDispensaRecusada] = useState<DispensaDaCobranca | null>(null);
  const [ocupado, setOcupado] = useState(false);
  const recusa = useRef<HTMLDivElement>(null);
  const primeiraOpcao = useRef<HTMLInputElement>(null);

  useEffect(() => {
    primeiraOpcao.current?.focus();
  }, []);

  useEffect(() => {
    if (dispensaRecusada !== null) {
      recusa.current?.focus();
    }
  }, [dispensaRecusada]);

  const dispensa: DispensaDaCobranca | null = dispensaRecusada ?? pendencia.cobranca.dispensa;
  const jaDispensada = dispensa !== null;
  const opcoes: DecisaoDaPendencia[] = jaDispensada
    ? ["manter", "mover"]
    : ["manter", "dispensar", "mover"];
  const nomes = { manter: T.d03Manter, dispensar: T.d03Dispensar, mover: T.d03Mover } as const;

  const pago = pendencia.pagamentos.reduce((soma, p) => soma + p.valorCentavos, 0);
  const mover = partes.reduce((soma, p) => soma + (centavosDoTexto(p.texto) ?? 0), 0);
  const situacao = jaDispensada ? "dispensada" : pendencia.cobranca.situacao;
  const idAviso = `${id}-aviso`;

  const chave = chaveDeNome(busca);
  const escolhidos = new Set(partes.map((p) => p.id));
  const opcoesDeDestino =
    candidatos === undefined || chave === ""
      ? []
      : candidatos
          .filter((c) => !escolhidos.has(c.id) && chaveDeNome(c.descricao).includes(chave))
          .sort(
            (a, b) =>
              Number(b.jogadorId === pendencia.jogador.id) -
              Number(a.jogadorId === pendencia.jogador.id),
          )
          .slice(0, LIMITE_DE_OPCOES);

  function idDaParte(cobrancaId: number): string {
    return `${id}-parte-${String(cobrancaId)}`;
  }

  function adicionar(candidato: Candidato): void {
    setPartes((atuais) => [...atuais, { ...candidato, texto: "", erro: null }]);
    setBusca("");
    setTimeout(() => {
      document.getElementById(idDaParte(candidato.id))?.focus();
    }, 0);
  }

  function mudarParte(cobrancaId: number, texto: string): void {
    setPartes((atuais) =>
      atuais.map((p) => (p.id === cobrancaId ? { ...p, texto, erro: null } : p)),
    );
  }

  function escolher(opcao: DecisaoDaPendencia): void {
    setEscolha(opcao);
    setFalha(false);
  }

  async function aplicar(): Promise<void> {
    if (escolha === null) return;
    setFalha(false);
    let destinos: DestinoComLinha[] = [];
    let motivoEnviado: string | null = null;

    if (escolha === "dispensar") {
      if (motivo.trim() === "") {
        setErroMotivo(T.d03SemMotivo);
        document.getElementById(`${id}-motivo`)?.focus();
        return;
      }
      setErroMotivo(null);
      motivoEnviado = motivo.trim();
    }

    if (escolha === "mover") {
      const lidas = partes.map((p) => ({ parte: p, valor: centavosDoTexto(p.texto) }));
      const invalidas = lidas.filter((l) => l.valor === null);
      if (invalidas.length > 0) {
        setPartes(
          lidas.map((l) => (l.valor === null ? { ...l.parte, erro: T.d03ParteInvalida } : l.parte)),
        );
        const primeira = invalidas[0];
        if (primeira !== undefined) document.getElementById(idDaParte(primeira.parte.id))?.focus();
        return;
      }
      if (!jaDispensada) {
        if (motivoMover.trim() === "") {
          setErroMotivoMover(T.d03SemMotivo);
          document.getElementById(`${id}-motivo-mover`)?.focus();
          return;
        }
        setErroMotivoMover(null);
        motivoEnviado = motivoMover.trim();
      }
      const calculados = destinosDoMovimento(
        pendencia.pagamentos,
        lidas.map((l) => ({ cobrancaId: l.parte.id, valorCentavos: l.valor ?? 0 })),
      );
      if (calculados === null) {
        const texto = T.d03SomaAcima(reais(mover), reais(pago));
        setPartes(lidas.map((l) => ({ ...l.parte, erro: texto })));
        return;
      }
      destinos = calculados;
    }

    setOcupado(true);
    try {
      await resolverPendencia(pendencia.id, {
        resolucao: escolha,
        motivo: motivoEnviado,
        destinos: destinos.map((d) => d.destino),
      });
      await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_PENDENCIAS });
      await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_COBRANCAS });
      aoResolver();
    } catch (erro) {
      setOcupado(false);
      tratarErro(erro, destinos);
    }
  }

  function tratarErro(erro: unknown, destinos: DestinoComLinha[]): void {
    if (!(erro instanceof ErroDaApi)) {
      setFalha(true);
      return;
    }
    const { problema } = erro;
    if (problema.codigo === "cobranca_ja_dispensada") {
      const atual = problema.dispensa as DispensaDaCobranca | undefined;
      setDispensaRecusada(atual ?? { motivo: "", data: "", origem: "" });
      setEscolha(null);
      setMotivo("");
      setErroMotivo(null);
      void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_PENDENCIAS });
      return;
    }
    if (problema.codigo === "motivo_vazio") {
      if (escolha === "dispensar") setErroMotivo(T.d03SemMotivo);
      else setErroMotivoMover(T.d03SemMotivo);
      return;
    }
    const itens = problema.itens ?? [];
    if (problema.status === 422 && itens.length > 0) {
      const erros = new Map<number, string>();
      let conhecidos = true;
      for (const item of itens) {
        const indice = Number(/^destinos\[(\d+)\]$/u.exec(item.ref)?.[1] ?? "-1");
        const linha = destinos[indice]?.linha;
        let texto = mensagemDaParte(item.codigo, item.dados);
        if (item.codigo === "soma_acima_do_pago") {
          texto = T.d03SomaAcima(reais(mover), reais(pago));
        }
        if (linha === undefined || texto === null) {
          conhecidos = false;
        } else if (!erros.has(linha)) {
          erros.set(linha, texto);
        }
      }
      setPartes((atuais) => atuais.map((p, linha) => ({ ...p, erro: erros.get(linha) ?? null })));
      if (!conhecidos) setFalha(true);
      void clienteDeConsultas.invalidateQueries({ queryKey: chaveEmAberto(null) });
      return;
    }
    setFalha(true);
  }

  function teclas(evento: KeyboardEvent<HTMLFormElement>): void {
    if (evento.key === "Escape" && !ocupado) {
      evento.preventDefault();
      aoCancelar();
    }
  }

  const desabilitado = ocupado || escolha === null || (escolha === "mover" && partes.length === 0);

  return (
    <div className="fundo-dialogo">
      <form
        className="dialogo largo"
        role="dialog"
        aria-modal="true"
        aria-labelledby={`${id}-titulo`}
        aria-describedby={jaDispensada ? idAviso : undefined}
        aria-busy={ocupado ? true : undefined}
        noValidate
        onKeyDown={teclas}
        onSubmit={(evento) => {
          evento.preventDefault();
          void aplicar();
        }}
      >
        <header>
          <h2 id={`${id}-titulo`}>{T.d03Titulo}</h2>
        </header>
        <div className="corpo">
          {dispensaRecusada !== null && (
            <div className="msg erro" role="alert" tabIndex={-1} ref={recusa}>
              {T.d03DispensarRecusado}
            </div>
          )}
          {falha && (
            <div className="msg erro" role="alert">
              {T.d03Erro}
            </div>
          )}
          {dispensa !== null && (
            <div className="msg aviso" id={idAviso}>
              {T.d03AvisoJaDispensada(dataCurta(dispensa.data), dispensa.motivo)}
            </div>
          )}
          <dl className="dados">
            <dt>{T.d03Jogo}</dt>
            <dd>{textoDoJogoDaPendencia(pendencia)}</dd>
            <dt>{T.d03Jogador}</dt>
            <dd>{pendencia.jogador.nome}</dd>
            <dt>{T.d03Cobranca}</dt>
            <dd>
              {[
                T.avulso,
                reais(pendencia.cobranca.valorCentavos),
                T.pago(reais(pago)),
                T.situacoesDaCobranca[situacao],
              ].join(" · ")}
            </dd>
            {dispensa !== null && (
              <>
                <dt>{T.d03DispensadaEm}</dt>
                <dd>{dataCurta(dispensa.data)}</dd>
                <dt>{T.d03MotivoDaDispensa}</dt>
                <dd>{dispensa.motivo}</dd>
              </>
            )}
            <dt>{T.d03Pagamentos}</dt>
            <dd>
              {pendencia.pagamentos.length === 0
                ? T.semPagamento
                : pendencia.pagamentos.map((p) => <div key={p.id}>{textoDoPagamento(p)}</div>)}
            </dd>
            <dt>{T.d03MotivoDaPendencia}</dt>
            <dd>{pendencia.motivo}</dd>
          </dl>
          <fieldset disabled={ocupado}>
            <legend>{T.d03OQueFazer}</legend>
            {opcoes.map((opcao, indice) => {
              const marcada = escolha === opcao;
              const radio = (
                <label className={marcada ? "opcao" : "opcao-bloco opcao"}>
                  <input
                    ref={indice === 0 ? primeiraOpcao : undefined}
                    type="radio"
                    name={`${id}-opcao`}
                    checked={marcada}
                    onChange={() => {
                      escolher(opcao);
                    }}
                  />{" "}
                  {nomes[opcao]}
                </label>
              );
              if (!marcada) {
                return <div key={opcao}>{radio}</div>;
              }
              return (
                <div key={opcao} className="opcao-bloco marcada">
                  {radio}
                  {opcao === "manter" && (
                    <p className="pequeno fraco" style={{ margin: 0 }}>
                      {jaDispensada ? T.d03AjudaManterDispensada : T.d03AjudaManter}
                    </p>
                  )}
                  {opcao === "dispensar" && (
                    <>
                      <div className={erroMotivo === null ? "campo" : "campo erro"}>
                        <label htmlFor={`${id}-motivo`}>{T.d03Motivo}</label>
                        <input
                          id={`${id}-motivo`}
                          value={motivo}
                          aria-invalid={erroMotivo === null ? undefined : true}
                          aria-describedby={erroMotivo === null ? undefined : `${id}-motivo-erro`}
                          onChange={(evento) => {
                            setMotivo(evento.target.value);
                            setErroMotivo(null);
                          }}
                        />
                        {erroMotivo !== null && (
                          <span className="msg-campo" id={`${id}-motivo-erro`}>
                            {erroMotivo}
                          </span>
                        )}
                      </div>
                      <p className="pequeno fraco" style={{ margin: 0 }}>
                        {T.d03AjudaDispensar}
                      </p>
                    </>
                  )}
                  {opcao === "mover" && (
                    <Mover
                      id={id}
                      nomeDoJogador={pendencia.jogador.nome}
                      partes={partes}
                      idDaParte={idDaParte}
                      aoMudarParte={mudarParte}
                      aoRemover={(cobrancaId) => {
                        setPartes((atuais) => atuais.filter((p) => p.id !== cobrancaId));
                      }}
                      busca={busca}
                      aoBuscar={setBusca}
                      opcoesDeDestino={opcoesDeDestino}
                      aoAdicionar={adicionar}
                      totais={T.d03Totais(
                        reais(pago),
                        reais(mover),
                        reais(Math.max(0, pago - mover)),
                      )}
                      jaDispensada={jaDispensada}
                      motivo={motivoMover}
                      erroMotivo={erroMotivoMover}
                      aoMudarMotivo={(texto) => {
                        setMotivoMover(texto);
                        setErroMotivoMover(null);
                      }}
                    />
                  )}
                </div>
              );
            })}
          </fieldset>
        </div>
        <footer>
          <button className="btn sec" type="button" disabled={ocupado} onClick={aoCancelar}>
            {T.d03Cancelar}
          </button>
          <button className="btn" type="submit" disabled={desabilitado}>
            {ocupado ? T.d03Aplicando : T.d03Aplicar}
          </button>
        </footer>
      </form>
    </div>
  );
}

interface PropriedadesDoMover {
  id: string;
  nomeDoJogador: string;
  partes: ParteNaTela[];
  idDaParte: (cobrancaId: number) => string;
  aoMudarParte: (cobrancaId: number, texto: string) => void;
  aoRemover: (cobrancaId: number) => void;
  busca: string;
  aoBuscar: (texto: string) => void;
  opcoesDeDestino: Candidato[];
  aoAdicionar: (candidato: Candidato) => void;
  totais: string;
  jaDispensada: boolean;
  motivo: string;
  erroMotivo: string | null;
  aoMudarMotivo: (texto: string) => void;
}

function Mover({
  id,
  nomeDoJogador,
  partes,
  idDaParte,
  aoMudarParte,
  aoRemover,
  busca,
  aoBuscar,
  opcoesDeDestino,
  aoAdicionar,
  totais,
  jaDispensada,
  motivo,
  erroMotivo,
  aoMudarMotivo,
}: PropriedadesDoMover) {
  const idBusca = `${id}-busca`;
  const idLista = `${id}-destinos`;
  return (
    <>
      <p className="pequeno fraco">{T.d03DoMesmoJogador(nomeDoJogador)}</p>
      {partes.length > 0 && (
        <table className="partes">
          <thead>
            <tr>
              <th scope="col">{T.d03Destino}</th>
              <th scope="col" className="valor">
                {T.d03Saldo}
              </th>
              <th scope="col" className="valor">
                {T.d03Parte}
              </th>
              <th scope="col">
                <span className="so-leitor">{T.d03Remover}</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {partes.map((parte) => {
              const idCampo = idDaParte(parte.id);
              const idErro = `${idCampo}-erro`;
              return (
                <tr key={parte.id}>
                  <td>{parte.descricao}</td>
                  <td className="valor">{reais(parte.saldoCentavos)}</td>
                  <td className="valor">
                    <label className="so-leitor" htmlFor={idCampo}>
                      {T.d03Parte}
                    </label>
                    <input
                      id={idCampo}
                      inputMode="decimal"
                      value={parte.texto}
                      aria-invalid={parte.erro === null ? undefined : true}
                      aria-describedby={parte.erro === null ? undefined : idErro}
                      onChange={(evento) => {
                        aoMudarParte(parte.id, evento.target.value);
                      }}
                    />
                    {parte.erro !== null && (
                      <span className="msg-campo" id={idErro}>
                        {parte.erro}
                      </span>
                    )}
                  </td>
                  <td>
                    <button
                      className="btn link peq"
                      type="button"
                      onClick={() => {
                        aoRemover(parte.id);
                      }}
                    >
                      {T.d03Remover}
                    </button>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      )}
      <div className="campo" style={{ marginBottom: 0 }}>
        <label htmlFor={idBusca}>{T.d03AdicionarDestino}</label>
        <input
          id={idBusca}
          type="search"
          role="combobox"
          autoComplete="off"
          placeholder={T.d03BuscarDestino}
          value={busca}
          aria-expanded={opcoesDeDestino.length > 0}
          aria-controls={idLista}
          aria-autocomplete="list"
          onChange={(evento) => {
            aoBuscar(evento.target.value);
          }}
          onKeyDown={(evento) => {
            if (evento.key === "Enter") {
              evento.preventDefault();
            }
          }}
        />
        {opcoesDeDestino.length > 0 && (
          <ul
            id={idLista}
            role="listbox"
            className="lista-opcoes"
            aria-label={T.d03DestinosEncontrados}
          >
            {opcoesDeDestino.map((candidato) => (
              <li
                key={candidato.id}
                role="option"
                aria-selected={false}
                tabIndex={-1}
                onMouseDown={(evento) => {
                  evento.preventDefault();
                }}
                onClick={() => {
                  aoAdicionar(candidato);
                }}
                onKeyDown={(evento) => {
                  if (evento.key === "Enter" || evento.key === " ") {
                    evento.preventDefault();
                    aoAdicionar(candidato);
                  }
                }}
              >
                {`${candidato.descricao} · ${T.saldo(reais(candidato.saldoCentavos))}`}
              </li>
            ))}
          </ul>
        )}
      </div>
      <p className="pequeno" style={{ marginTop: "8px" }} role="status">
        {totais}
      </p>
      {jaDispensada ? (
        <p style={{ margin: 0 }}>{T.d03OrigemContinuaDispensada}</p>
      ) : (
        <>
          <div className={erroMotivo === null ? "campo" : "campo erro"}>
            <label htmlFor={`${id}-motivo-mover`}>{T.d03MotivoMover}</label>
            <input
              id={`${id}-motivo-mover`}
              value={motivo}
              aria-invalid={erroMotivo === null ? undefined : true}
              aria-describedby={erroMotivo === null ? undefined : `${id}-motivo-mover-erro`}
              onChange={(evento) => {
                aoMudarMotivo(evento.target.value);
              }}
            />
            {erroMotivo !== null && (
              <span className="msg-campo" id={`${id}-motivo-mover-erro`}>
                {erroMotivo}
              </span>
            )}
          </div>
          <p className="pequeno fraco" style={{ margin: 0 }}>
            {T.d03AjudaMover}
          </p>
        </>
      )}
    </>
  );
}
