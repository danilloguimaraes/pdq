// T-03 Jogadores (UC-02 passos 1 e 2, UC-17 A4; protótipo t03-jogadores.html).
// Lista com miniatura (foto ou iniciais, decorativa), busca por nome ou apelido e filtros de situação e benefício.
// Contatos não aparecem e não entram na busca.
import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { useDeferredValue, useId, useState } from "react";
import { Link, useLocation, useSearchParams } from "react-router";
import {
  CHAVE_JOGADORES,
  listarJogadores,
  type JogadorNaLista,
  type Situacao,
} from "../../api/jogadores.ts";
import { FotoOuIniciais } from "../../componentes/FotoOuIniciais.tsx";
import { textoDaPosicao, textoDoTipo } from "../t04-jogador/textos.ts";

const TEXTOS = {
  titulo: "Jogadores",
  novoJogador: "Novo jogador",
  busca: "Buscar por nome ou apelido",
  situacao: "Situação",
  ativos: "Ativos",
  inativos: "Inativos",
  todos: "Todos",
  beneficio: "Benefício",
  comBeneficio: "Com benefício",
  colunas: {
    nome: "Nome",
    tipo: "Tipo",
    posicao: "Posição padrão",
    convidante: "Convidado por",
    apelidos: "Apelidos",
    situacao: "Situação",
    beneficio: "Benefício",
  },
  ativo: "Ativo",
  inativo: "Inativo",
  vazio: "Nenhum jogador cadastrado. Cadastre o primeiro ou rode a migração do Histórico.",
  semResultado: (busca: string) => `Nenhum jogador encontrado para '${busca}'.`,
  semBeneficio: "Nenhum jogador com benefício.",
  erro: "Não foi possível carregar os jogadores. Tente de novo.",
  tentarDeNovo: "Tentar de novo",
  total: (n: number, situacao: Situacao, comBeneficio: boolean) => {
    const palavra = n === 1 ? "jogador" : "jogadores";
    const sufixo =
      situacao === "ativos"
        ? n === 1
          ? " ativo"
          : " ativos"
        : situacao === "inativos"
          ? n === 1
            ? " inativo"
            : " inativos"
          : "";
    return `${String(n)} ${palavra}${sufixo}${comBeneficio ? " com benefício" : ""}`;
  },
} as const;

/** Estado de navegação de T-03: mensagem de sucesso vinda de T-04. */
export interface EstadoDaLista {
  mensagem?: string;
}

function etiquetaDeBeneficio(percentual: number): string {
  return percentual === 100 ? "Isenção" : `Abatimento ${String(percentual)}%`;
}

function textoDoBeneficio(percentual: number, contribuicao: string): string {
  return percentual === 100
    ? `Isenção · ${contribuicao}`
    : `Abatimento de ${String(percentual)}% · ${contribuicao}`;
}

function Apelidos({ jogador }: { jogador: JogadorNaLista }) {
  if (jogador.apelidos.length === 0) return <>—</>;
  const primeiros = jogador.apelidos.slice(0, 3).map((a) => a.texto);
  const resto = jogador.apelidos.length - primeiros.length;
  return (
    <>
      {primeiros.join(", ")}
      {resto > 0 && <span className="fraco"> +{resto}</span>}
    </>
  );
}

function CelulaDoNome({ jogador, comEtiqueta }: { jogador: JogadorNaLista; comEtiqueta: boolean }) {
  return (
    <span className="com-avatar">
      <FotoOuIniciais
        nome={jogador.nome}
        iniciais={jogador.iniciais}
        url={jogador.foto?.miniaturaUrl ?? null}
        decorativa
      />
      <Link to={`/jogadores/${String(jogador.id)}`}>{jogador.nome}</Link>
      {comEtiqueta && jogador.beneficio !== null && (
        <span className="etq info">{etiquetaDeBeneficio(jogador.beneficio.percentual)}</span>
      )}
    </span>
  );
}

function EtiquetaDeSituacao({ ativo }: { ativo: boolean }) {
  return ativo ? (
    <span className="etq sucesso">{TEXTOS.ativo}</span>
  ) : (
    <span className="etq">{TEXTOS.inativo}</span>
  );
}

export function TelaJogadores() {
  const local = useLocation();
  const [parametros] = useSearchParams();
  const mensagem = (local.state as EstadoDaLista | null)?.mensagem;
  const idBusca = useId();
  const idSituacao = useId();
  const idBeneficio = useId();
  const [busca, setBusca] = useState("");
  const [situacao, setSituacao] = useState<Situacao>("ativos");
  const [comBeneficio, setComBeneficio] = useState(parametros.get("comBeneficio") === "1");
  const buscaAdiada = useDeferredValue(busca.trim());

  const filtro = { busca: buscaAdiada, situacao, comBeneficio };
  const consulta = useQuery({
    queryKey: [...CHAVE_JOGADORES, filtro],
    queryFn: () => listarJogadores(filtro),
    placeholderData: keepPreviousData,
  });

  const filtros = (
    <form
      className="barra-filtros"
      role="search"
      onSubmit={(evento) => {
        evento.preventDefault();
      }}
    >
      <div className="campo">
        <label htmlFor={idBusca}>{TEXTOS.busca}</label>
        <input
          id={idBusca}
          type="search"
          size={32}
          value={busca}
          onChange={(evento) => {
            setBusca(evento.target.value);
          }}
        />
      </div>
      <div className="campo">
        <label htmlFor={idSituacao}>{TEXTOS.situacao}</label>
        <select
          id={idSituacao}
          value={situacao}
          onChange={(evento) => {
            setSituacao(evento.target.value as Situacao);
          }}
        >
          <option value="ativos">{TEXTOS.ativos}</option>
          <option value="inativos">{TEXTOS.inativos}</option>
          <option value="todos">{TEXTOS.todos}</option>
        </select>
      </div>
      <div className="campo">
        <label htmlFor={idBeneficio}>{TEXTOS.beneficio}</label>
        <select
          id={idBeneficio}
          value={comBeneficio ? "com" : "todos"}
          onChange={(evento) => {
            setComBeneficio(evento.target.value === "com");
          }}
        >
          <option value="todos">{TEXTOS.todos}</option>
          <option value="com">{TEXTOS.comBeneficio}</option>
        </select>
      </div>
    </form>
  );

  // Primeira carga: só o esqueleto. A tela aparece inteira quando a lista chega, para que a contagem de linhas e o
  // título correspondam sempre à mesma lista. Trocas de filtro mantêm a lista anterior até a nova chegar.
  if (consulta.isPending) {
    return (
      <div className="cartao" aria-busy="true">
        <span className="com-avatar">
          <span className="avatar" aria-hidden="true"></span>
          <span className="esqueleto" style={{ width: "60%" }}></span>
        </span>
        <span className="esqueleto" style={{ width: "90%" }}></span>
        <span className="esqueleto" style={{ width: "85%" }}></span>
      </div>
    );
  }

  let conteudo;
  if (consulta.isError) {
    conteudo = (
      <div className="msg erro" role="alert">
        <p>{TEXTOS.erro}</p>
        <button
          className="btn sec peq"
          type="button"
          onClick={() => {
            void consulta.refetch();
          }}
        >
          {TEXTOS.tentarDeNovo}
        </button>
      </div>
    );
  } else if (consulta.data.length === 0) {
    conteudo = (
      <div className="vazio" role="status">
        <p>
          {buscaAdiada !== ""
            ? TEXTOS.semResultado(buscaAdiada)
            : comBeneficio
              ? TEXTOS.semBeneficio
              : TEXTOS.vazio}
        </p>
      </div>
    );
  } else {
    const jogadores = consulta.data;
    conteudo = (
      <>
        <p className="fraco pequeno" role="status">
          {TEXTOS.total(jogadores.length, situacao, comBeneficio)}
        </p>
        <div className="tabela-moldura">
          <table>
            <thead>
              <tr>
                <th scope="col">{TEXTOS.colunas.nome}</th>
                <th scope="col">{TEXTOS.colunas.tipo}</th>
                {comBeneficio ? (
                  <th scope="col">{TEXTOS.colunas.beneficio}</th>
                ) : (
                  <th scope="col">{TEXTOS.colunas.posicao}</th>
                )}
                <th scope="col">{TEXTOS.colunas.convidante}</th>
                {!comBeneficio && <th scope="col">{TEXTOS.colunas.apelidos}</th>}
                <th scope="col">{TEXTOS.colunas.situacao}</th>
              </tr>
            </thead>
            <tbody>
              {jogadores.map((jogador) => (
                <tr key={jogador.id}>
                  <td>
                    <CelulaDoNome jogador={jogador} comEtiqueta={!comBeneficio} />
                  </td>
                  <td>{textoDoTipo(jogador.tipo)}</td>
                  {comBeneficio ? (
                    <td>
                      {jogador.beneficio === null
                        ? "—"
                        : textoDoBeneficio(
                            jogador.beneficio.percentual,
                            jogador.beneficio.contribuicao,
                          )}
                    </td>
                  ) : (
                    <td>{textoDaPosicao(jogador.posicaoPadrao)}</td>
                  )}
                  <td>{jogador.convidante?.nome ?? "—"}</td>
                  {!comBeneficio && (
                    <td>
                      <Apelidos jogador={jogador} />
                    </td>
                  )}
                  <td>
                    <EtiquetaDeSituacao ativo={jogador.ativo} />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </>
    );
  }

  return (
    <>
      <div className="cabecalho">
        <div>
          <h1>{TEXTOS.titulo}</h1>
        </div>
        <Link className="btn" to="/jogadores/novo">
          {TEXTOS.novoJogador}
        </Link>
      </div>
      {mensagem !== undefined && (
        <div className="msg sucesso" role="status">
          {mensagem}
        </div>
      )}
      {filtros}
      {conteudo}
    </>
  );
}
