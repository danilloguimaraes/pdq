// T-04 Jogador em modo edição (UC-02 A1 a A9, E2 a E7; protótipo t04-jogador.html).
// Topo com foto ou iniciais e as ações de foto; cartões Dados, Contatos, Apelidos, Benefício e Situação.
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useId, useRef, useState } from "react";
import { Link, useNavigate, useParams } from "react-router";
import {
  CHAVE_JOGADORES,
  alterarJogador,
  chaveDoJogador,
  definirFoto,
  definirSituacao,
  excluirJogador,
  removerFoto,
  verJogador,
  type DadosDoJogador,
  type Jogador,
} from "../../api/jogadores.ts";
import { CampoDeArquivo } from "../../componentes/CampoDeArquivo.tsx";
import { Dialogo } from "../../componentes/Dialogo.tsx";
import { FotoOuIniciais } from "../../componentes/FotoOuIniciais.tsx";
import { dataCurta } from "../../util/datas.ts";
import { CamposDeDados, type ValoresDosDados } from "./CamposDeDados.tsx";
import { CartaoApelidos } from "./CartaoApelidos.tsx";
import { CartaoContatos } from "./CartaoContatos.tsx";
import {
  codigoDoErro,
  errosDeCampo,
  fotoRecusada,
  SEM_ERROS,
  type ErrosDoFormulario,
} from "./erros.ts";
import { TEXTOS_JOGADOR as T, textoDaPosicao, textoDoTipo } from "./textos.ts";

interface Mensagem {
  erro: boolean;
  texto: string;
}

type Exclusao = "fechada" | "confirmar" | "bloqueada";

function valoresDe(jogador: Jogador): ValoresDosDados {
  return {
    nome: jogador.nome,
    tipo: jogador.tipo,
    posicaoPadrao: jogador.posicaoPadrao,
    convidante: jogador.convidante,
  };
}

/** Cartão Dados em edição (CT-API-07). */
function CartaoDados({
  jogador,
  aoMensagem,
}: {
  jogador: Jogador;
  aoMensagem: (mensagem: Mensagem | null) => void;
}) {
  const clienteDeConsultas = useQueryClient();
  const [valores, setValores] = useState<ValoresDosDados>(() => valoresDe(jogador));
  const [erros, setErros] = useState<ErrosDoFormulario>(SEM_ERROS);
  const [alerta, setAlerta] = useState<string | null>(null);
  const [confirmarNome, setConfirmarNome] = useState(false);
  const refAlerta = useRef<HTMLDivElement>(null);

  const gravacao = useMutation({
    mutationFn: (dados: DadosDoJogador) => alterarJogador(jogador.id, dados),
  });

  async function salvar(confirmar: boolean): Promise<void> {
    setErros(SEM_ERROS);
    setAlerta(null);
    aoMensagem(null);
    try {
      const atualizado = await gravacao.mutateAsync({
        nome: valores.nome,
        tipo: valores.tipo,
        posicaoPadrao: valores.posicaoPadrao,
        convidanteId: valores.convidante?.id ?? null,
        confirmar,
      });
      setConfirmarNome(false);
      clienteDeConsultas.setQueryData(chaveDoJogador(jogador.id), atualizado);
      void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_JOGADORES });
      setValores(valoresDe(atualizado));
      aoMensagem({ erro: false, texto: T.alteracoesSalvas });
    } catch (erro) {
      setConfirmarNome(false);
      if (codigoDoErro(erro) === "confirmacao_necessaria") {
        setConfirmarNome(true);
        return;
      }
      const deCampo = errosDeCampo(erro);
      setErros(deCampo ?? SEM_ERROS);
      setAlerta(deCampo === null ? T.falhaAoSalvar : T.camposInvalidos);
      requestAnimationFrame(() => refAlerta.current?.focus());
    }
  }

  return (
    <form
      className="cartao"
      noValidate
      onSubmit={(evento) => {
        evento.preventDefault();
        void salvar(false);
      }}
    >
      <h2>{T.dados}</h2>
      {alerta !== null && (
        <div className="msg erro" role="alert" tabIndex={-1} ref={refAlerta}>
          {alerta}
        </div>
      )}
      <CamposDeDados
        cadastro={false}
        valores={valores}
        aoMudar={setValores}
        erroNome={erros.nome}
        erroConvidante={erros.convidante}
      />
      {valores.tipo !== jogador.tipo && (
        <div className="msg info" role="status">
          {T.mudancaDeTipo}
        </div>
      )}
      <div className="acoes">
        <button className="btn" type="submit" disabled={gravacao.isPending}>
          {gravacao.isPending ? (
            <>
              <span className="giro" aria-hidden="true"></span> {T.salvando}
            </>
          ) : (
            T.salvar
          )}
        </button>
        <Link className="btn link" to="/jogadores">
          {T.cancelar}
        </Link>
      </div>
      {confirmarNome && (
        <Dialogo
          alerta={false}
          titulo={T.tituloNomeRepetido}
          texto={T.nomeRepetidoEdicao(valores.nome.trim())}
          cancelar={T.voltar}
          confirmar={T.salvar}
          ocupado={gravacao.isPending}
          aoCancelar={() => {
            setConfirmarNome(false);
          }}
          aoConfirmar={() => {
            void salvar(true);
          }}
        />
      )}
    </form>
  );
}

/** Formulário "Nova foto" (CT-API-41; UC-02 A6, A7, E5, E7). */
function FormularioDeFoto({
  jogador,
  aoFechar,
  aoMensagem,
}: {
  jogador: Jogador;
  aoFechar: () => void;
  aoMensagem: (mensagem: Mensagem | null) => void;
}) {
  const clienteDeConsultas = useQueryClient();
  const idTitulo = useId();
  const campo = useRef<HTMLInputElement>(null);
  const [arquivo, setArquivo] = useState<File | null>(null);
  const [recusada, setRecusada] = useState(false);

  const envio = useMutation({
    mutationFn: (escolhido: File) => definirFoto(jogador.id, escolhido),
  });

  useEffect(() => {
    campo.current?.focus();
  }, []);

  async function enviar(): Promise<void> {
    if (arquivo === null) return;
    setRecusada(false);
    aoMensagem(null);
    try {
      const resposta = await envio.mutateAsync(arquivo);
      clienteDeConsultas.setQueryData<Jogador>(chaveDoJogador(jogador.id), (atual) =>
        atual === undefined ? atual : { ...atual, foto: resposta.foto },
      );
      void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_JOGADORES });
      aoFechar();
      aoMensagem({ erro: false, texto: T.fotoSalva });
    } catch (erro) {
      if (fotoRecusada(erro)) {
        setRecusada(true);
      } else {
        aoMensagem({ erro: true, texto: T.falhaSalvarFoto });
      }
    }
  }

  return (
    <form
      className="cartao"
      style={{ maxWidth: "560px" }}
      aria-labelledby={idTitulo}
      onSubmit={(evento) => {
        evento.preventDefault();
        void enviar();
      }}
    >
      <h2 id={idTitulo}>{T.foto}</h2>
      <p className="fraco pequeno">{T.notaFoto}</p>
      <CampoDeArquivo
        refCampo={campo}
        rotulo={T.novaFoto}
        ajuda={recusada ? T.fotoAtualContinua : T.ajudaFoto}
        erro={recusada ? T.fotoInvalida : null}
        aoEscolher={setArquivo}
      />
      <div className="acoes">
        <button className="btn" type="submit" disabled={envio.isPending}>
          {envio.isPending ? (
            <>
              <span className="giro" aria-hidden="true"></span> {T.enviandoFoto}
            </>
          ) : (
            T.salvarFoto
          )}
        </button>
        <button className="btn link" type="button" disabled={envio.isPending} onClick={aoFechar}>
          {T.cancelar}
        </button>
      </div>
    </form>
  );
}

function CartaoBeneficio({ jogador }: { jogador: Jogador }) {
  const idTitulo = useId();
  const beneficio = jogador.beneficio;
  return (
    <section className="cartao" aria-labelledby={idTitulo}>
      <h2 id={idTitulo}>{T.beneficio}</h2>
      {beneficio === null ? (
        <p className="fraco">{T.semBeneficio}</p>
      ) : (
        <>
          <p className="numero-grande" style={{ fontSize: "var(--texto-xl)", marginBottom: "4px" }}>
            {beneficio.isencao ? "Isenção" : `Abatimento de ${String(beneficio.percentual)}%`}
          </p>
          <dl className="dados">
            <dt>{T.contribuicao}</dt>
            <dd>{beneficio.contribuicao}</dd>
            <dt>{T.concedidoEm}</dt>
            <dd>{dataCurta(beneficio.desde)}</dd>
          </dl>
        </>
      )}
    </section>
  );
}

function Perfil({ jogador }: { jogador: Jogador }) {
  const navegar = useNavigate();
  const clienteDeConsultas = useQueryClient();
  const [mensagem, setMensagem] = useState<Mensagem | null>(null);
  const [fotoAberta, setFotoAberta] = useState(false);
  const [removerAberto, setRemoverAberto] = useState(false);
  const [exclusao, setExclusao] = useState<Exclusao>("fechada");

  const remocaoDaFoto = useMutation({ mutationFn: () => removerFoto(jogador.id) });
  const situacao = useMutation({
    mutationFn: (ativo: boolean) => definirSituacao(jogador.id, ativo),
  });
  const exclusaoDoJogador = useMutation({ mutationFn: () => excluirJogador(jogador.id) });

  async function confirmarRemocaoDaFoto(): Promise<void> {
    setMensagem(null);
    try {
      await remocaoDaFoto.mutateAsync();
      clienteDeConsultas.setQueryData<Jogador>(chaveDoJogador(jogador.id), (atual) =>
        atual === undefined ? atual : { ...atual, foto: null },
      );
      void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_JOGADORES });
      setMensagem({ erro: false, texto: T.fotoRemovida });
    } catch {
      setMensagem({ erro: true, texto: T.falhaRemoverFoto });
    }
    setRemoverAberto(false);
  }

  async function mudarSituacao(ativo: boolean): Promise<void> {
    setMensagem(null);
    try {
      const atualizado = await situacao.mutateAsync(ativo);
      clienteDeConsultas.setQueryData(chaveDoJogador(jogador.id), atualizado);
      void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_JOGADORES });
      setMensagem({ erro: false, texto: ativo ? T.jogadorReativado : T.jogadorInativado });
    } catch {
      setMensagem({ erro: true, texto: T.falhaAoSalvar });
    }
    setExclusao("fechada");
  }

  async function excluir(): Promise<void> {
    setMensagem(null);
    try {
      await exclusaoDoJogador.mutateAsync();
      clienteDeConsultas.removeQueries({ queryKey: chaveDoJogador(jogador.id) });
      await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_JOGADORES });
      await navegar("/jogadores", { replace: true });
    } catch (erro) {
      if (codigoDoErro(erro) === "jogador_com_registros") {
        setExclusao("bloqueada");
      } else {
        setExclusao("fechada");
        setMensagem({ erro: true, texto: T.falhaAoSalvar });
      }
    }
  }

  const id = String(jogador.id);
  return (
    <>
      <p className="pequeno">
        <Link to="/jogadores">{T.jogadores}</Link> ›
      </p>
      {mensagem !== null && (
        <div
          className={mensagem.erro ? "msg erro" : "msg sucesso"}
          role={mensagem.erro ? "alert" : "status"}
        >
          {mensagem.texto}
        </div>
      )}
      <div className="cabecalho">
        <div className="perfil-topo">
          <FotoOuIniciais
            nome={jogador.nome}
            iniciais={jogador.iniciais}
            url={jogador.foto?.url ?? null}
            grande
          />
          <div>
            <h1>{jogador.nome}</h1>
            <p className="sub">
              <span className={jogador.ativo ? "etq sucesso" : "etq"}>
                {jogador.ativo ? T.ativo : T.inativo}
              </span>
              {" · "}
              {textoDoTipo(jogador.tipo)} · {textoDaPosicao(jogador.posicaoPadrao)}
            </p>
            <div className="acoes" style={{ marginTop: "4px" }}>
              <button
                className="btn link peq"
                type="button"
                onClick={() => {
                  setMensagem(null);
                  setFotoAberta(true);
                }}
              >
                {jogador.foto === null ? T.adicionarFoto : T.trocarFoto}
              </button>
              {jogador.foto !== null && (
                <button
                  className="btn link peq"
                  type="button"
                  onClick={() => {
                    setMensagem(null);
                    setRemoverAberto(true);
                  }}
                >
                  {T.removerFoto}
                </button>
              )}
            </div>
          </div>
        </div>
        <div className="acoes">
          <Link className="btn sec" to={`/jogadores/${id}/presencas`}>
            {T.presencas}
          </Link>
          <Link className="btn sec" to={`/jogadores/${id}/cobrancas`}>
            {T.cobrancas}
          </Link>
        </div>
      </div>
      {fotoAberta && (
        <FormularioDeFoto
          jogador={jogador}
          aoMensagem={setMensagem}
          aoFechar={() => {
            setFotoAberta(false);
          }}
        />
      )}
      <div className="grade-2">
        <CartaoDados jogador={jogador} aoMensagem={setMensagem} />
        <div>
          <CartaoContatos jogador={jogador} />
          <CartaoApelidos jogador={jogador} />
        </div>
      </div>
      <CartaoBeneficio jogador={jogador} />
      <section className="cartao">
        <h2>{T.situacao}</h2>
        <p>{jogador.ativo ? T.situacaoAtivo : T.situacaoInativo}</p>
        <div className="acoes">
          <button
            className="btn sec"
            type="button"
            disabled={situacao.isPending}
            onClick={() => {
              void mudarSituacao(!jogador.ativo);
            }}
          >
            {jogador.ativo ? T.inativar : T.reativar}
          </button>
          <button
            className="btn perigo-sec"
            type="button"
            onClick={() => {
              setMensagem(null);
              setExclusao("confirmar");
            }}
          >
            {T.excluirJogador}
          </button>
        </div>
      </section>
      {removerAberto && (
        <Dialogo
          perigo
          titulo={T.removerFoto}
          texto={T.confirmarRemoverFoto(jogador.nome)}
          cancelar={T.cancelar}
          confirmar={T.removerFoto}
          ocupado={remocaoDaFoto.isPending}
          textoOcupado={T.removendo}
          aoCancelar={() => {
            setRemoverAberto(false);
          }}
          aoConfirmar={() => {
            void confirmarRemocaoDaFoto();
          }}
        />
      )}
      {exclusao === "confirmar" && (
        <Dialogo
          perigo
          titulo={T.excluirJogador}
          texto={T.confirmarExclusao(jogador.nome)}
          cancelar={T.cancelar}
          confirmar={T.excluir}
          ocupado={exclusaoDoJogador.isPending}
          aoCancelar={() => {
            setExclusao("fechada");
          }}
          aoConfirmar={() => {
            void excluir();
          }}
        />
      )}
      {exclusao === "bloqueada" && (
        <Dialogo
          titulo={T.naoEPossivelExcluir}
          texto={T.exclusaoBloqueada(jogador.nome)}
          cancelar={T.cancelar}
          confirmar={jogador.ativo ? T.inativar : T.cancelar}
          ocupado={situacao.isPending}
          aoCancelar={() => {
            setExclusao("fechada");
          }}
          aoConfirmar={() => {
            if (jogador.ativo) {
              void mudarSituacao(false);
            } else {
              setExclusao("fechada");
            }
          }}
        />
      )}
    </>
  );
}

export function TelaJogador() {
  const { id } = useParams();
  const numero = Number(id);
  const valido = Number.isInteger(numero) && numero > 0;
  const consulta = useQuery({
    queryKey: chaveDoJogador(numero),
    queryFn: () => verJogador(numero),
    enabled: valido,
  });

  if (!valido || (consulta.isError && codigoDoErro(consulta.error) === "nao_encontrado")) {
    return (
      <>
        <p className="pequeno">
          <Link to="/jogadores">{T.jogadores}</Link> ›
        </p>
        <div className="vazio" role="status">
          <p>{T.naoEncontrado}</p>
        </div>
      </>
    );
  }
  if (consulta.isError) {
    return (
      <div className="msg erro" role="alert">
        <p>{T.erroAoCarregar}</p>
      </div>
    );
  }
  if (consulta.isPending) {
    return (
      <p className="fraco" aria-busy="true">
        {T.carregando}
      </p>
    );
  }
  return <Perfil key={consulta.data.id} jogador={consulta.data} />;
}
