// Item da conferência de T-09 (UC-05 passos 6 a 13, A1 a A5; protótipo t09-lista.html, estados Conferência e
// Ações do item). Nada é gravado aqui: as escolhas ficam na conferência até a confirmação.
import { useId, useState, type ChangeEvent, type SyntheticEvent } from "react";
import type { JogadorNaLista, Posicao, TipoDeJogador } from "../../api/jogadores.ts";
import type { JogadorDoCasamento, Secao } from "../../api/lista.ts";
import { chaveDeNome } from "../../util/textos.ts";
import {
  apelidoNovo,
  idDoItem,
  NOME_DA_SECAO,
  nomeDaPosicao,
  nomeDoItem,
  nomeDoTipo,
  SECOES,
  type ItemDaConferencia,
  type JogadorACadastrar,
} from "./conferencia.ts";
import { TEXTOS_LISTA as T } from "./textos.ts";

/** Dados da edição do item (A4). */
export interface DadosDoItem {
  secao: Secao;
  numero: number | null;
  nomeComoEscrito: string;
  anotacao: string | null;
}

interface Propriedades {
  item: ItemDaConferencia;
  jogadores: readonly JogadorNaLista[];
  jogadoresPorId: ReadonlyMap<number, JogadorNaLista> | null;
  erros: readonly string[];
  aoMudar: (item: ItemDaConferencia) => void;
  aoJogarNaLinha: () => void;
  aoRemover: () => void;
  aoEditar: (dados: DadosDoItem) => Promise<void>;
}

const OUTRO = "outro";

function paraJogadorDoCasamento(jogador: JogadorNaLista): JogadorDoCasamento {
  return {
    id: jogador.id,
    nome: jogador.nome,
    tipo: jogador.tipo,
    ativo: jogador.ativo,
    posicaoPadrao: jogador.posicaoPadrao,
  };
}

/** Lê o número do item: vazio é sem número; o resto tem de ser inteiro maior que zero. */
function lerNumero(texto: string): number | null | "invalido" {
  const limpo = texto.trim();
  if (limpo === "") return null;
  if (!/^\d+$/.test(limpo)) return "invalido";
  const numero = Number(limpo);
  return numero > 0 ? numero : "invalido";
}

function Etiquetas({ item }: { item: ItemDaConferencia }) {
  const inativo = item.escolhido !== null && !item.escolhido.ativo;
  return (
    <>
      {item.classificacao === "reconhecido" && <span className="etq sucesso">{T.reconhecido}</span>}
      {item.classificacao === "duvida" && <span className="etq aviso">{T.duvida}</span>}
      {item.classificacao === "novo" && <span className="etq info">{T.novo}</span>}
      {inativo && <span className="etq">{T.inativo}</span>}
    </>
  );
}

function Situacao({ item }: { item: ItemDaConferencia }) {
  if (item.situacao === "presente") return <span className="etq sucesso">{T.presente}</span>;
  if (item.situacao === "falta") return <span className="etq erro">{T.falta}</span>;
  return <span className="etq">{T.reserva}</span>;
}

/** Busca de jogador de "Outro jogador…" e "Ligar a jogador existente". */
function BuscaDeJogador({
  jogadores,
  aoEscolher,
  aoCancelar,
}: {
  jogadores: readonly JogadorNaLista[];
  aoEscolher: (jogador: JogadorNaLista) => void;
  aoCancelar: () => void;
}) {
  const id = useId();
  const [busca, setBusca] = useState("");
  const chave = chaveDeNome(busca);
  const encontrados =
    chave === ""
      ? []
      : jogadores
          .filter(
            (jogador) =>
              chaveDeNome(jogador.nome).includes(chave) ||
              jogador.apelidos.some((apelido) => chaveDeNome(apelido.texto).includes(chave)),
          )
          .slice(0, 10);
  return (
    <div>
      <div className="campo" style={{ margin: "8px 0" }}>
        <label htmlFor={id}>{T.buscarJogador}</label>
        <input
          id={id}
          type="search"
          value={busca}
          autoFocus
          onChange={(evento) => {
            setBusca(evento.target.value);
          }}
        />
      </div>
      {chave !== "" && encontrados.length === 0 && (
        <p className="pequeno fraco">{T.nenhumJogadorEncontrado}</p>
      )}
      {encontrados.length > 0 && (
        <ul className="lista-simples pequeno">
          {encontrados.map((jogador) => (
            <li key={jogador.id}>
              <span>
                {jogador.nome} · {nomeDoTipo(jogador.tipo)} · {nomeDaPosicao(jogador.posicaoPadrao)}
                {!jogador.ativo && ` · ${T.inativo}`}
              </span>
              <button
                className="btn link peq"
                type="button"
                onClick={() => {
                  aoEscolher(jogador);
                }}
              >
                {T.escolher}
              </button>
            </li>
          ))}
        </ul>
      )}
      <button className="btn link peq" type="button" onClick={aoCancelar}>
        {T.cancelar}
      </button>
    </div>
  );
}

/** Formulário curto de cadastro no item (A2, RN-24). */
function FormularioDeCadastro({
  item,
  jogadores,
  aoUsar,
  aoCancelar,
}: {
  item: ItemDaConferencia;
  jogadores: readonly JogadorNaLista[];
  aoUsar: (novo: JogadorACadastrar) => void;
  aoCancelar: () => void;
}) {
  const base = item.novo ?? item.sugestao;
  const [nome, setNome] = useState(base.nome);
  const [tipo, setTipo] = useState<TipoDeJogador>(base.tipo);
  const [posicao, setPosicao] = useState<Posicao | null>(base.posicaoPadrao);
  const [convidante, setConvidante] = useState(base.convidante);
  const [erro, setErro] = useState<string | null>(null);
  const ids = {
    nome: useId(),
    tipo: useId(),
    posicao: useId(),
    convidante: useId(),
    erro: useId(),
  };

  const opcoesDeConvidante = jogadores
    .filter((jogador) => jogador.ativo)
    .map((jogador) => ({ id: jogador.id, nome: jogador.nome }));
  if (convidante !== null && !opcoesDeConvidante.some((opcao) => opcao.id === convidante.id)) {
    opcoesDeConvidante.unshift(convidante);
  }

  function usar(evento: SyntheticEvent<HTMLFormElement>): void {
    evento.preventDefault();
    const limpo = nome.trim();
    if (limpo === "") {
      setErro(T.nomeObrigatorio);
      return;
    }
    aoUsar({ nome: limpo, tipo, posicaoPadrao: posicao, convidante });
  }

  function escolherConvidante(evento: ChangeEvent<HTMLSelectElement>): void {
    const id = Number(evento.target.value);
    const escolhido = opcoesDeConvidante.find((opcao) => opcao.id === id);
    setConvidante(escolhido ?? null);
  }

  return (
    <form
      className="subform"
      aria-label={T.formularioCadastro(
        item.numero === null ? item.nomeComoEscrito : String(item.numero),
      )}
      onSubmit={usar}
      noValidate
    >
      <div className="linha-campos">
        <div className={erro === null ? "campo" : "campo erro"}>
          <label htmlFor={ids.nome}>{T.nome}</label>
          <input
            id={ids.nome}
            value={nome}
            aria-invalid={erro !== null}
            aria-describedby={erro === null ? undefined : ids.erro}
            onChange={(evento) => {
              setNome(evento.target.value);
            }}
          />
          {erro !== null && (
            <span className="msg-campo" id={ids.erro}>
              {erro}
            </span>
          )}
        </div>
        <div className="campo">
          <label htmlFor={ids.tipo}>{T.tipo}</label>
          <select
            id={ids.tipo}
            value={tipo}
            onChange={(evento) => {
              setTipo(evento.target.value as TipoDeJogador);
            }}
          >
            <option value="avulso">{T.avulso}</option>
            <option value="mensalista">{T.mensalista}</option>
          </select>
        </div>
        <div className="campo">
          <label htmlFor={ids.posicao}>{T.posicao}</label>
          <select
            id={ids.posicao}
            value={posicao ?? ""}
            onChange={(evento) => {
              const valor = evento.target.value;
              setPosicao(valor === "" ? null : (valor as Posicao));
            }}
          >
            <option value="">{T.naoInformada}</option>
            <option value="linha">{T.posicaoLinha}</option>
            <option value="goleiro">{T.posicaoGoleiro}</option>
          </select>
        </div>
        <div className="campo">
          <label htmlFor={ids.convidante}>{T.convidadoPor}</label>
          <select
            id={ids.convidante}
            value={convidante === null ? "" : String(convidante.id)}
            onChange={escolherConvidante}
          >
            <option value="">{T.ninguem}</option>
            {opcoesDeConvidante.map((opcao) => (
              <option key={opcao.id} value={String(opcao.id)}>
                {opcao.nome}
              </option>
            ))}
          </select>
        </div>
      </div>
      <p className="pequeno fraco">{T.dadosSugeridos}</p>
      <div className="acoes">
        <button className="btn peq" type="submit">
          {T.usarEstesDados}
        </button>
        <button className="btn link peq" type="button" onClick={aoCancelar}>
          {T.cancelar}
        </button>
      </div>
    </form>
  );
}

/** Edição do item (A4): seção, número, nome como escrito e anotação. */
export function EdicaoDoItem({
  inicial,
  comSecao,
  aoAplicar,
  aoCancelar,
}: {
  inicial: DadosDoItem;
  comSecao: boolean;
  aoAplicar: (dados: DadosDoItem) => Promise<void>;
  aoCancelar: () => void;
}) {
  const [secao, setSecao] = useState<Secao>(inicial.secao);
  const [numero, setNumero] = useState(inicial.numero === null ? "" : String(inicial.numero));
  const [nome, setNome] = useState(inicial.nomeComoEscrito);
  const [anotacao, setAnotacao] = useState(inicial.anotacao ?? "");
  const [erro, setErro] = useState<string | null>(null);
  const [aplicando, setAplicando] = useState(false);
  const ids = { secao: useId(), numero: useId(), nome: useId(), anotacao: useId() };

  async function aplicar(): Promise<void> {
    const lido = lerNumero(numero);
    if (lido === "invalido") {
      setErro(T.numeroInvalido);
      return;
    }
    if (nome.trim() === "") {
      setErro(T.nomeObrigatorio);
      return;
    }
    setErro(null);
    setAplicando(true);
    try {
      await aoAplicar({
        secao,
        numero: lido,
        nomeComoEscrito: nome.trim(),
        anotacao: anotacao.trim() === "" ? null : anotacao.trim(),
      });
    } catch {
      setErro(T.falhaClassificar);
      setAplicando(false);
    }
  }

  return (
    <div className="subform">
      <div className="linha-campos">
        {comSecao && (
          <div className="campo">
            <label htmlFor={ids.secao}>{T.secao}</label>
            <select
              id={ids.secao}
              value={secao}
              onChange={(evento) => {
                setSecao(evento.target.value as Secao);
              }}
            >
              {SECOES.map((opcao) => (
                <option key={opcao} value={opcao}>
                  {NOME_DA_SECAO[opcao]}
                </option>
              ))}
            </select>
          </div>
        )}
        <div className="campo">
          <label htmlFor={ids.numero}>{T.numero}</label>
          <input
            id={ids.numero}
            value={numero}
            size={3}
            inputMode="numeric"
            onChange={(evento) => {
              setNumero(evento.target.value);
            }}
          />
        </div>
        <div className="campo">
          <label htmlFor={ids.nome}>{T.nome}</label>
          <input
            id={ids.nome}
            value={nome}
            onChange={(evento) => {
              setNome(evento.target.value);
            }}
          />
        </div>
        <div className="campo">
          <label htmlFor={ids.anotacao}>{T.anotacao}</label>
          <input
            id={ids.anotacao}
            value={anotacao}
            onChange={(evento) => {
              setAnotacao(evento.target.value);
            }}
          />
        </div>
      </div>
      {erro !== null && <span className="msg-campo">{erro}</span>}
      <div className="acoes">
        <button
          className="btn peq"
          type="button"
          disabled={aplicando}
          onClick={() => {
            void aplicar();
          }}
        >
          {T.aplicar}
        </button>
        <button className="btn link peq" type="button" onClick={aoCancelar} disabled={aplicando}>
          {T.cancelar}
        </button>
      </div>
    </div>
  );
}

export function ItemDaLista({
  item,
  jogadores,
  jogadoresPorId,
  erros,
  aoMudar,
  aoJogarNaLinha,
  aoRemover,
  aoEditar,
}: Propriedades) {
  const idSelecao = useId();
  const idErros = useId();
  const [buscando, setBuscando] = useState(false);
  const [cadastrando, setCadastrando] = useState(false);
  const [menuAberto, setMenuAberto] = useState(false);
  const [editando, setEditando] = useState(false);

  const opcoes: JogadorDoCasamento[] = [];
  for (const jogador of [item.reconhecido, ...item.candidatos, item.escolhido]) {
    if (jogador !== null && !opcoes.some((opcao) => opcao.id === jogador.id)) {
      opcoes.push(jogador);
    }
  }
  const comSelecao = item.classificacao !== "novo" || item.escolhido !== null;
  const apelido = apelidoNovo(item, jogadoresPorId);
  const tipo = item.escolhido?.tipo ?? item.novo?.tipo ?? null;
  const comErro = erros.length > 0;

  function escolher(jogador: JogadorDoCasamento | null): void {
    setBuscando(false);
    setCadastrando(false);
    aoMudar({ ...item, escolhido: jogador, novo: jogador === null ? item.novo : null });
  }

  function mudarSelecao(evento: ChangeEvent<HTMLSelectElement>): void {
    const valor = evento.target.value;
    if (valor === OUTRO) {
      setBuscando(true);
      return;
    }
    if (valor === "") {
      setBuscando(false);
      aoMudar({ ...item, escolhido: null });
      return;
    }
    escolher(opcoes.find((opcao) => String(opcao.id) === valor) ?? null);
  }

  const valorDaSelecao = buscando
    ? OUTRO
    : item.escolhido === null
      ? ""
      : String(item.escolhido.id);

  return (
    <div
      className={`item ${item.classificacao}${comErro ? " com-erro" : ""}`}
      role="group"
      aria-label={nomeDoItem(item)}
      id={idDoItem(item)}
      tabIndex={-1}
    >
      <span className="n">{item.numero ?? "—"}</span>
      <div>
        <div className="linha">
          <span className="escrito">{item.nomeComoEscrito}</span>
          {item.anotacao !== null && <span className="anot">{item.anotacao}</span>}
          <Etiquetas item={item} />
        </div>

        {comSelecao && (
          <div className="linha pequeno">
            <label htmlFor={idSelecao}>{T.jogador}</label>
            <select
              id={idSelecao}
              value={valorDaSelecao}
              aria-invalid={comErro}
              aria-describedby={comErro ? idErros : undefined}
              onChange={mudarSelecao}
            >
              {item.escolhido === null && <option value="">{T.escolhaOJogador}</option>}
              {opcoes.map((opcao) => (
                <option key={opcao.id} value={String(opcao.id)}>
                  {opcao.nome}
                </option>
              ))}
              <option value={OUTRO}>{T.outroJogador}</option>
            </select>
            {tipo !== null && <span className="fraco">{nomeDoTipo(tipo)}</span>}
          </div>
        )}

        {!comSelecao && item.novo !== null && !cadastrando && (
          <div className="linha pequeno">
            <span>
              {T.jogadorACadastrar} <strong>{item.novo.nome}</strong>
            </span>
            <span className="fraco">
              {nomeDoTipo(item.novo.tipo)} · {nomeDaPosicao(item.novo.posicaoPadrao)}
              {item.novo.convidante !== null &&
                ` · ${T.convidadoPorNome(item.novo.convidante.nome)}`}
            </span>
            <button
              className="btn link peq"
              type="button"
              onClick={() => {
                setCadastrando(true);
              }}
            >
              {T.alterarDados}
            </button>
          </div>
        )}

        {!comSelecao && item.novo === null && !buscando && (
          <div className="linha">
            <button
              className="btn sec peq"
              type="button"
              onClick={() => {
                setCadastrando(false);
                setBuscando(true);
              }}
            >
              {T.ligarAJogador}
            </button>
            <button
              className="btn sec peq"
              type="button"
              aria-expanded={cadastrando}
              onClick={() => {
                setCadastrando(true);
              }}
            >
              {T.cadastrarJogador}
            </button>
          </div>
        )}

        {buscando && (
          <BuscaDeJogador
            jogadores={jogadores}
            aoEscolher={(jogador) => {
              escolher(paraJogadorDoCasamento(jogador));
            }}
            aoCancelar={() => {
              setBuscando(false);
            }}
          />
        )}

        {cadastrando && (
          <FormularioDeCadastro
            item={item}
            jogadores={jogadores}
            aoUsar={(novo) => {
              setCadastrando(false);
              aoMudar({ ...item, escolhido: null, novo });
            }}
            aoCancelar={() => {
              setCadastrando(false);
            }}
          />
        )}

        {apelido !== null && (
          <span className="nota">{T.apelidoNovo(item.nomeComoEscrito, apelido)}</span>
        )}
        {item.movidoDaReserva && <span className="nota">{T.movidoParaLinha}</span>}

        {editando && (
          <EdicaoDoItem
            inicial={item}
            comSecao
            aoAplicar={async (dados) => {
              await aoEditar(dados);
              setEditando(false);
            }}
            aoCancelar={() => {
              setEditando(false);
            }}
          />
        )}

        {comErro && (
          <div id={idErros}>
            {erros.map((erro) => (
              <span className="msg-campo" key={erro}>
                {erro}
              </span>
            ))}
          </div>
        )}
      </div>
      <div className="direita">
        <Situacao item={item} />
        {item.secao === "reserva" ? (
          <button className="btn link peq" type="button" onClick={aoJogarNaLinha}>
            {T.jogouNaLinha}
          </button>
        ) : (
          <label className="opcao pequeno">
            <input
              type="checkbox"
              checked={item.situacao === "falta"}
              onChange={(evento) => {
                aoMudar({ ...item, situacao: evento.target.checked ? "falta" : "presente" });
              }}
            />{" "}
            {T.faltou}
          </label>
        )}
        <div>
          <button
            className="btn link peq"
            type="button"
            aria-expanded={menuAberto}
            onClick={() => {
              setMenuAberto(!menuAberto);
            }}
          >
            {T.maisAcoes}
          </button>
          {menuAberto && (
            <div className="cartao" style={{ padding: "8px", margin: "4px 0 0" }}>
              <button
                className="btn link peq"
                type="button"
                onClick={() => {
                  setMenuAberto(false);
                  setEditando(true);
                }}
              >
                {T.editarItem}
              </button>
              <br />
              <button
                className="btn link peq"
                type="button"
                onClick={() => {
                  setMenuAberto(false);
                  aoRemover();
                }}
              >
                {T.removerItem}
              </button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
