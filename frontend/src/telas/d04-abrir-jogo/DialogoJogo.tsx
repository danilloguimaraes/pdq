// D-04 Abrir jogo (UC-04 passos 1 a 7, A1, A2, E2; protótipo d04-abrir-jogo.html). Abre um jogo ou, em edição,
// corrige data e local do jogo aberto. Data que já tem jogo pede confirmação no próprio diálogo (RN-13); data fora
// dos dias de jogo só é indicada, sem pergunta (RN-14).
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useId, useRef, useState, type KeyboardEvent } from "react";
import { Link, useNavigate } from "react-router";
import { ErroDaApi } from "../../api/cliente.ts";
import {
  abrirJogo,
  CHAVE_DIAS_DE_JOGO,
  CHAVE_JOGOS,
  chaveDoJogo,
  editarJogo,
  listarDiasDeJogo,
  listarJogos,
  type DiasDeJogo,
  type JogoNaData,
  type JogoResumo,
} from "../../api/jogos.ts";
import { CHAVE_LOCAIS, listarLocais, type LocalNaLista } from "../../api/locais.ts";
import { useSessao } from "../../app/sessao.ts";
import { dataCurta } from "../../util/datas.ts";
import { dataSugerida, textoDaIndicacao, tipoDoDia } from "./indicacao.ts";
import { TEXTOS_JOGOS as T } from "./textos.ts";

interface Propriedades {
  /** Sem jogo: abre um jogo novo. Com jogo: edita data e local (A2). */
  jogo?: JogoResumo;
  aoFechar: () => void;
  /** Em edição, chamado com o jogo salvo. */
  aoSalvar?: (jogo: JogoResumo) => void;
}

const NOME_DA_SITUACAO = { aberto: T.aberto, conferido: T.conferido } as const;
const NOME_DA_ORIGEM = { sistema: "sistema", migracao: "migração" } as const;

export function DialogoJogo({ jogo, aoFechar, aoSalvar }: Propriedades) {
  const idTitulo = useId();
  const edicao = jogo !== undefined;
  const titulo = edicao ? T.d04TituloEdicao : T.d04Titulo;
  const sessao = useSessao();
  const locais = useQuery({ queryKey: CHAVE_LOCAIS, queryFn: listarLocais });
  const dias = useQuery({ queryKey: CHAVE_DIAS_DE_JOGO, queryFn: listarDiasDeJogo });
  const doSistema = useQuery({
    queryKey: [...CHAVE_JOGOS, { origem: "sistema" }],
    queryFn: () => listarJogos({ origem: "sistema" }),
    enabled: !edicao,
  });

  const pronto =
    sessao.data !== undefined &&
    locais.data !== undefined &&
    dias.data !== undefined &&
    (edicao || doSistema.data !== undefined);
  const falhou = locais.isError || dias.isError || (!edicao && doSistema.isError);

  let localSugerido = "";
  if (!edicao && doSistema.data !== undefined && doSistema.data.length > 0) {
    const ultimo = doSistema.data.reduce((a, b) => (b.id > a.id ? b : a));
    localSugerido = String(ultimo.local.id);
  }

  return (
    <div className="fundo-dialogo">
      {pronto ? (
        <Formulario
          titulo={titulo}
          jogo={jogo}
          locais={locais.data}
          dias={dias.data}
          dataInicial={jogo?.data ?? dataSugerida(dias.data, sessao.data.hoje)}
          ajudaDaData={
            edicao
              ? undefined
              : dias.data.length === 0
                ? T.d04AjudaDataHoje
                : T.d04AjudaDataDiaDeJogo
          }
          localInicial={jogo === undefined ? localSugerido : String(jogo.local.id)}
          aoFechar={aoFechar}
          aoSalvar={aoSalvar}
        />
      ) : (
        <div className="dialogo" role="dialog" aria-modal="true" aria-labelledby={idTitulo}>
          <header>
            <h2 id={idTitulo}>{titulo}</h2>
          </header>
          <div className="corpo">
            {falhou ? (
              <div className="msg erro" role="alert">
                {T.d04Erro}
              </div>
            ) : (
              <p className="fraco" aria-busy="true">
                {T.d04Carregando}
              </p>
            )}
          </div>
          <footer>
            <button className="btn sec" type="button" onClick={aoFechar}>
              {T.cancelar}
            </button>
          </footer>
        </div>
      )}
    </div>
  );
}

interface PropriedadesDoFormulario {
  titulo: string;
  jogo: JogoResumo | undefined;
  locais: LocalNaLista[];
  dias: DiasDeJogo[];
  dataInicial: string;
  ajudaDaData: string | undefined;
  localInicial: string;
  aoFechar: () => void;
  aoSalvar: ((jogo: JogoResumo) => void) | undefined;
}

function Formulario({
  titulo,
  jogo,
  locais,
  dias,
  dataInicial,
  ajudaDaData,
  localInicial,
  aoFechar,
  aoSalvar,
}: PropriedadesDoFormulario) {
  const edicao = jogo !== undefined;
  const navegar = useNavigate();
  const clienteDeConsultas = useQueryClient();
  const id = useId();
  const [data, setData] = useState(dataInicial);
  const [localId, setLocalId] = useState(localInicial);
  const [conta, setConta] = useState(true);
  const [erroDaData, setErroDaData] = useState<string | null>(null);
  const [erroDoLocal, setErroDoLocal] = useState<string | null>(null);
  const [jogosNaData, setJogosNaData] = useState<JogoNaData[] | null>(null);
  const [falha, setFalha] = useState(false);
  const [ocupado, setOcupado] = useState(false);
  const campoData = useRef<HTMLInputElement>(null);
  const campoLocal = useRef<HTMLSelectElement>(null);
  const aviso = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (jogosNaData !== null) {
      aviso.current?.focus();
    }
  }, [jogosNaData]);

  const semLocais = locais.length === 0;
  const tipo = data === "" ? null : tipoDoDia(dias, data);

  async function gravar(confirmar: boolean): Promise<void> {
    setFalha(false);
    let invalido = false;
    if (data === "") {
      setErroDaData(T.d04SemData);
      invalido = true;
    } else {
      setErroDaData(null);
    }
    if (localId === "") {
      setErroDoLocal(T.d04SemLocal);
      invalido = true;
    } else {
      setErroDoLocal(null);
    }
    if (invalido) {
      if (data === "") campoData.current?.focus();
      else campoLocal.current?.focus();
      return;
    }

    setOcupado(true);
    try {
      if (edicao) {
        const salvo = await editarJogo(jogo.id, { data, localId: Number(localId), confirmar });
        await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_JOGOS });
        await clienteDeConsultas.invalidateQueries({ queryKey: chaveDoJogo(jogo.id) });
        aoSalvar?.(salvo);
      } else {
        const aberto = await abrirJogo({
          data,
          localId: Number(localId),
          contaNasPartidas: conta,
          confirmar,
        });
        await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_JOGOS });
        await navegar(`/jogos/${String(aberto.id)}`);
      }
    } catch (erro) {
      setOcupado(false);
      if (!(erro instanceof ErroDaApi)) {
        setFalha(true);
        return;
      }
      const { problema } = erro;
      if (problema.codigo === "confirmacao_necessaria" && Array.isArray(problema.jogosNaData)) {
        setJogosNaData(problema.jogosNaData as JogoNaData[]);
      } else if (problema.codigo === "data_vazia") {
        setErroDaData(T.d04SemData);
      } else if (problema.codigo === "local_vazio" || problema.codigo === "local_inexistente") {
        setErroDoLocal(T.d04SemLocal);
        void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_LOCAIS });
      } else {
        setFalha(true);
      }
    }
  }

  function corrigirData(): void {
    setJogosNaData(null);
    campoData.current?.focus();
  }

  function teclas(evento: KeyboardEvent<HTMLFormElement>): void {
    if (evento.key === "Escape" && !ocupado) {
      evento.preventDefault();
      aoFechar();
    }
  }

  const idData = `${id}-data`;
  const idLocal = `${id}-local`;
  const idIndicacao = `${id}-indicacao`;
  const idErroData = `${id}-erro-data`;
  const idAjudaData = `${id}-ajuda-data`;
  const idErroLocal = `${id}-erro-local`;
  const idAjudaMarcacao = `${id}-ajuda-marcacao`;
  const descricaoData = [
    erroDaData !== null ? idErroData : null,
    tipo !== null ? idIndicacao : null,
    ajudaDaData !== undefined ? idAjudaData : null,
  ]
    .filter((parte) => parte !== null)
    .join(" ");

  let rodape;
  if (jogosNaData !== null) {
    rodape = (
      <>
        <button className="btn sec" type="button" disabled={ocupado} onClick={corrigirData}>
          {T.d04CorrigirData}
        </button>
        <button
          className="btn"
          type="button"
          disabled={ocupado}
          onClick={() => {
            void gravar(true);
          }}
        >
          {ocupado
            ? edicao
              ? T.salvando
              : T.abrindo
            : edicao
              ? T.d04SalvarMesmoAssim
              : T.d04AbrirOutro}
        </button>
      </>
    );
  } else {
    rodape = (
      <>
        <button className="btn sec" type="button" disabled={ocupado} onClick={aoFechar}>
          {T.cancelar}
        </button>
        <button className="btn" type="submit" disabled={ocupado || semLocais}>
          {ocupado ? (edicao ? T.salvando : T.abrindo) : edicao ? T.salvar : T.d04Titulo}
        </button>
      </>
    );
  }

  return (
    <form
      className="dialogo"
      role="dialog"
      aria-modal="true"
      aria-labelledby={`${id}-titulo`}
      noValidate
      onKeyDown={teclas}
      onSubmit={(evento) => {
        evento.preventDefault();
        if (jogosNaData === null) {
          void gravar(false);
        }
      }}
    >
      <header>
        <h2 id={`${id}-titulo`}>{titulo}</h2>
      </header>
      <div className="corpo">
        {falha && (
          <div className="msg erro" role="alert">
            {T.d04Erro}
          </div>
        )}
        {semLocais && (
          <div className="msg aviso">
            {T.d04SemLocalCadastrado} <Link to="/configuracoes/locais">{T.d04IrParaLocais}</Link>
          </div>
        )}
        <div className={erroDaData === null ? "campo" : "campo erro"}>
          <label htmlFor={idData}>{T.d04Data}</label>
          <input
            ref={campoData}
            id={idData}
            type="date"
            value={data}
            autoFocus
            disabled={ocupado}
            aria-invalid={erroDaData === null ? undefined : true}
            aria-describedby={descricaoData === "" ? undefined : descricaoData}
            onChange={(evento) => {
              setData(evento.target.value);
              setJogosNaData(null);
            }}
          />
          {erroDaData !== null && (
            <span className="msg-campo" id={idErroData}>
              {erroDaData}
            </span>
          )}
          {data !== "" && (
            <p className="indicacao-dia" id={idIndicacao} role="status" aria-live="polite">
              {textoDaIndicacao(dias, data)}
            </p>
          )}
          {ajudaDaData !== undefined && (
            <span className="ajuda" id={idAjudaData}>
              {ajudaDaData}
            </span>
          )}
        </div>
        <div className={erroDoLocal === null ? "campo" : "campo erro"}>
          <label htmlFor={idLocal}>{T.d04Local}</label>
          <select
            ref={campoLocal}
            id={idLocal}
            value={localId}
            disabled={ocupado || semLocais}
            aria-invalid={erroDoLocal === null ? undefined : true}
            aria-describedby={erroDoLocal === null ? undefined : idErroLocal}
            onChange={(evento) => {
              setLocalId(evento.target.value);
              setJogosNaData(null);
            }}
          >
            <option value="">{T.d04EscolhaOLocal}</option>
            {locais.map((local) => (
              <option key={local.id} value={String(local.id)}>
                {local.nome}
              </option>
            ))}
          </select>
          {erroDoLocal !== null && (
            <span className="msg-campo" id={idErroLocal}>
              {erroDoLocal}
            </span>
          )}
          {!edicao && localInicial !== "" && erroDoLocal === null && (
            <span className="ajuda">{T.d04AjudaLocal}</span>
          )}
        </div>
        {!edicao && (
          <>
            <label className="opcao" style={{ marginBottom: "2px" }}>
              <input
                type="checkbox"
                checked={conta}
                disabled={ocupado}
                aria-describedby={idAjudaMarcacao}
                onChange={(evento) => {
                  setConta(evento.target.checked);
                }}
              />{" "}
              {T.d04Marcacao}
            </label>
            <p
              className="ajuda pequeno fraco"
              id={idAjudaMarcacao}
              style={{ margin: "0 0 0 24px" }}
            >
              {T.d04AjudaMarcacao}
            </p>
          </>
        )}
        {jogosNaData !== null && (
          <div className="msg aviso" role="alert" tabIndex={-1} ref={aviso}>
            <p style={{ marginBottom: "4px" }}>
              {T.d04JaExiste(jogosNaData.length, dataCurta(data))}
            </p>
            <ul className="jogos-data">
              {jogosNaData.map((existente) => (
                <li key={existente.id}>
                  <span>
                    {T.d04JogoDaData(
                      existente.local.nome,
                      NOME_DA_SITUACAO[existente.situacao],
                      NOME_DA_ORIGEM[existente.origem],
                    )}
                  </span>
                  <Link to={`/jogos/${String(existente.id)}`} onClick={aoFechar}>
                    {T.d04VerEsseJogo}
                  </Link>
                </li>
              ))}
            </ul>
            <p style={{ fontWeight: 600 }}>{edicao ? T.d04PerguntaMover : T.d04PerguntaAbrir}</p>
          </div>
        )}
      </div>
      <footer>{rodape}</footer>
    </form>
  );
}
