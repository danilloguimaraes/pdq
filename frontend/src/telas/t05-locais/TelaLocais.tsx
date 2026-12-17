// T-05 Locais (UC-03 passos 1 a 5, A1, A2, E1, E2; protótipo t05-locais.html).
// Lista os locais com o número de jogos; o nome leva ao perfil (T-05b). Adicionar, renomear na linha e excluir.
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useId, useRef, useState } from "react";
import { Link } from "react-router";
import { ErroDaApi } from "../../api/cliente.ts";
import {
  CHAVE_LOCAIS,
  cadastrarLocal,
  excluirLocal,
  listarLocais,
  renomearLocal,
  type LocalNaLista,
} from "../../api/locais.ts";
import { CampoDeTexto } from "../../componentes/CampoDeTexto.tsx";
import { Dialogo } from "../../componentes/Dialogo.tsx";
import { erroDoNome } from "./erros.ts";
import { TEXTOS_LOCAIS as T } from "./textos.ts";

interface Mensagem {
  erro: boolean;
  texto: string;
}

/** Linha em modo de renomear: campo do nome, Salvar e Cancelar (A1). */
function LinhaRenomeando({
  local,
  aoTerminar,
  aoMensagem,
}: {
  local: LocalNaLista;
  aoTerminar: () => void;
  aoMensagem: (mensagem: Mensagem | null) => void;
}) {
  const clienteDeConsultas = useQueryClient();
  const idCampo = useId();
  const idErro = `${idCampo}-erro`;
  const [nome, setNome] = useState(local.nome);
  const [erro, setErro] = useState<string | null>(null);
  const gravacao = useMutation({ mutationFn: (novo: string) => renomearLocal(local.id, novo) });

  async function salvar(): Promise<void> {
    setErro(null);
    aoMensagem(null);
    try {
      await gravacao.mutateAsync(nome);
      await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_LOCAIS });
      void clienteDeConsultas.invalidateQueries({ queryKey: ["local", local.id] });
      aoMensagem({ erro: false, texto: T.localRenomeado });
      aoTerminar();
    } catch (falha) {
      const doNome = erroDoNome(falha);
      if (doNome !== null) {
        setErro(doNome);
      } else {
        aoMensagem({ erro: true, texto: T.falhaAoSalvar });
      }
    }
  }

  return (
    <tr>
      <td>
        <div className={erro === null ? "campo" : "campo erro"} style={{ margin: 0 }}>
          <label className="so-leitor" htmlFor={idCampo}>
            {T.nomeDoLocal}
          </label>
          <input
            id={idCampo}
            value={nome}
            autoFocus
            aria-invalid={erro === null ? undefined : true}
            aria-describedby={erro === null ? undefined : idErro}
            onChange={(evento) => {
              setNome(evento.target.value);
            }}
            onKeyDown={(evento) => {
              if (evento.key === "Enter") {
                evento.preventDefault();
                void salvar();
              } else if (evento.key === "Escape") {
                evento.preventDefault();
                aoTerminar();
              }
            }}
          />
          {erro !== null && (
            <span className="msg-campo" id={idErro}>
              {erro}
            </span>
          )}
        </div>
      </td>
      <td className="valor">{local.jogos}</td>
      <td>
        <div className="acoes">
          <button
            className="btn peq"
            type="button"
            disabled={gravacao.isPending}
            onClick={() => {
              void salvar();
            }}
          >
            {gravacao.isPending ? T.salvando : T.salvar}
          </button>
          <button
            className="btn link peq"
            type="button"
            disabled={gravacao.isPending}
            onClick={aoTerminar}
          >
            {T.cancelar}
          </button>
        </div>
      </td>
    </tr>
  );
}

function LinhaDoLocal({
  local,
  aoRenomear,
  aoExcluir,
}: {
  local: LocalNaLista;
  aoRenomear: () => void;
  aoExcluir: () => void;
}) {
  const idBloqueio = useId();
  const bloqueado = local.jogos > 0;
  return (
    <tr>
      <td>
        <Link to={`/configuracoes/locais/${String(local.id)}`}>{local.nome}</Link>
      </td>
      <td className="valor">{local.jogos}</td>
      <td>
        <div className="acoes">
          <button className="btn link peq" type="button" onClick={aoRenomear}>
            {T.renomear}
          </button>
          {bloqueado ? (
            <>
              <button className="btn link peq" type="button" disabled aria-describedby={idBloqueio}>
                {T.excluir}
              </button>
              <span className="pequeno fraco" id={idBloqueio}>
                {T.exclusaoBloqueada}
              </span>
            </>
          ) : (
            <button className="btn link peq" type="button" onClick={aoExcluir}>
              {T.excluir}
            </button>
          )}
        </div>
      </td>
    </tr>
  );
}

export function TelaLocais() {
  const clienteDeConsultas = useQueryClient();
  const [novoNome, setNovoNome] = useState("");
  const [erroDoNovo, setErroDoNovo] = useState<string | null>(null);
  const [mensagem, setMensagem] = useState<Mensagem | null>(null);
  const [renomeando, setRenomeando] = useState<number | null>(null);
  const [excluindo, setExcluindo] = useState<LocalNaLista | null>(null);
  const campoNovo = useRef<HTMLInputElement>(null);

  const consulta = useQuery({ queryKey: CHAVE_LOCAIS, queryFn: listarLocais });
  const cadastro = useMutation({ mutationFn: cadastrarLocal });
  const exclusao = useMutation({ mutationFn: excluirLocal });

  async function adicionar(): Promise<void> {
    setErroDoNovo(null);
    setMensagem(null);
    try {
      await cadastro.mutateAsync(novoNome);
      await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_LOCAIS });
      setNovoNome("");
      setMensagem({ erro: false, texto: T.localAdicionado });
    } catch (falha) {
      const doNome = erroDoNome(falha);
      if (doNome !== null) {
        setErroDoNovo(doNome);
        campoNovo.current?.focus();
      } else {
        setMensagem({ erro: true, texto: T.falhaAoSalvar });
      }
    }
  }

  async function excluir(local: LocalNaLista): Promise<void> {
    setMensagem(null);
    try {
      await exclusao.mutateAsync(local.id);
      setExcluindo(null);
      await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_LOCAIS });
      clienteDeConsultas.removeQueries({ queryKey: ["local", local.id] });
      setMensagem({ erro: false, texto: T.localExcluido });
    } catch (falha) {
      setExcluindo(null);
      const comJogos = falha instanceof ErroDaApi && falha.problema.codigo === "local_com_jogos";
      setMensagem({ erro: true, texto: comJogos ? T.exclusaoBloqueada : T.falhaAoExcluir });
      void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_LOCAIS });
    }
  }

  const formulario = (
    <form
      className="barra-filtros"
      noValidate
      onSubmit={(evento) => {
        evento.preventDefault();
        void adicionar();
      }}
    >
      <CampoDeTexto
        rotulo={T.novoLocal}
        valor={novoNome}
        erro={erroDoNovo}
        refCampo={campoNovo}
        aoMudar={setNovoNome}
      />
      <button className="btn" type="submit" disabled={cadastro.isPending}>
        {cadastro.isPending ? T.adicionando : T.adicionar}
      </button>
    </form>
  );

  let conteudo;
  if (consulta.isPending) {
    conteudo = (
      <div className="cartao" style={{ maxWidth: "720px" }} aria-busy="true">
        <span className="esqueleto" style={{ width: "70%" }}></span>
        <span className="esqueleto" style={{ width: "60%" }}></span>
      </div>
    );
  } else if (consulta.isError) {
    conteudo = (
      <div className="msg erro" role="alert">
        <p>{T.erroAoCarregar}</p>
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
  } else {
    conteudo = (
      <div className="tabela-moldura" style={{ maxWidth: "720px" }}>
        <table>
          <thead>
            <tr>
              <th scope="col">{T.colunaLocal}</th>
              <th scope="col" className="valor">
                {T.colunaJogos}
              </th>
              <th scope="col">
                <span className="so-leitor">{T.acoes}</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {consulta.data.map((local) =>
              renomeando === local.id ? (
                <LinhaRenomeando
                  key={local.id}
                  local={local}
                  aoMensagem={setMensagem}
                  aoTerminar={() => {
                    setRenomeando(null);
                  }}
                />
              ) : (
                <LinhaDoLocal
                  key={local.id}
                  local={local}
                  aoRenomear={() => {
                    setMensagem(null);
                    setRenomeando(local.id);
                  }}
                  aoExcluir={() => {
                    setMensagem(null);
                    setExcluindo(local);
                  }}
                />
              ),
            )}
          </tbody>
        </table>
      </div>
    );
  }

  return (
    <>
      <div className="cabecalho">
        <h1>{T.titulo}</h1>
      </div>
      {mensagem !== null &&
        (mensagem.erro ? (
          <div className="msg erro" role="alert">
            {mensagem.texto}
          </div>
        ) : (
          <div className="msg sucesso" role="status">
            {mensagem.texto}
          </div>
        ))}
      {formulario}
      {conteudo}
      {excluindo !== null && (
        <Dialogo
          titulo={T.tituloExcluir}
          texto={T.confirmarExclusao(excluindo.nome)}
          confirmar={T.excluir}
          cancelar={T.cancelar}
          textoOcupado={T.excluindo}
          ocupado={exclusao.isPending}
          perigo
          aoConfirmar={() => {
            void excluir(excluindo);
          }}
          aoCancelar={() => {
            setExcluindo(null);
          }}
        />
      )}
    </>
  );
}
