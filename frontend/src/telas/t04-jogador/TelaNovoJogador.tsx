// T-04 Jogador em modo cadastro (UC-02 passos 3 a 6, A5, E1 a E6; protótipo t04-jogador.html#cadastro).
// Jogador, apelidos, contatos e foto vão num pedido só: com qualquer recusa, nada é gravado.
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useId, useRef, useState, type SyntheticEvent } from "react";
import { Link, useNavigate } from "react-router";
import {
  CAMPOS_DE_CONTATO,
  CHAVE_JOGADORES,
  cadastrarJogador,
  type DadosDoCadastro,
  type TextosDeContatos,
} from "../../api/jogadores.ts";
import { CampoDeArquivo } from "../../componentes/CampoDeArquivo.tsx";
import { CampoDeTexto } from "../../componentes/CampoDeTexto.tsx";
import { Dialogo } from "../../componentes/Dialogo.tsx";
import { chaveDeNome } from "../../util/textos.ts";
import type { EstadoDaLista } from "../t03-jogadores/TelaJogadores.tsx";
import { CamposDeDados, type ValoresDosDados } from "./CamposDeDados.tsx";
import { codigoDoErro, errosDeCampo, SEM_ERROS, type ErrosDoFormulario } from "./erros.ts";
import {
  ROTULOS_DE_CONTATO,
  TEXTOS_JOGADOR as T,
  TIPO_DO_CAMPO_DE_CONTATO,
  textoDaOrigem,
} from "./textos.ts";

const CONTATOS_VAZIOS: TextosDeContatos = {
  telefone: "",
  email: "",
  whatsapp: "",
  instagram: "",
  linkedin: "",
  facebook: "",
};

export function TelaNovoJogador() {
  const navegar = useNavigate();
  const clienteDeConsultas = useQueryClient();
  const idApelido = useId();
  const idErroApelido = useId();
  const alerta = useRef<HTMLDivElement>(null);

  const [dados, setDados] = useState<ValoresDosDados>({
    nome: "",
    tipo: "avulso",
    posicaoPadrao: null,
    convidante: null,
    origem: "",
  });
  const [foto, setFoto] = useState<File | null>(null);
  const [contatos, setContatos] = useState<TextosDeContatos>(CONTATOS_VAZIOS);
  const [apelidos, setApelidos] = useState<string[]>([]);
  const [novoApelido, setNovoApelido] = useState("");
  const [erroApelido, setErroApelido] = useState<string | null>(null);
  const [erros, setErros] = useState<ErrosDoFormulario>(SEM_ERROS);
  const [mensagemDeErro, setMensagemDeErro] = useState<string | null>(null);
  const [confirmarNome, setConfirmarNome] = useState(false);

  const cadastro = useMutation({
    mutationFn: (pedido: { dados: DadosDoCadastro; foto: File | null }) =>
      cadastrarJogador(pedido.dados, pedido.foto),
  });

  async function salvar(confirmar: boolean): Promise<void> {
    setErros(SEM_ERROS);
    setMensagemDeErro(null);
    const temContato = CAMPOS_DE_CONTATO.some((campo) => contatos[campo].trim() !== "");
    const pedido: DadosDoCadastro = {
      nome: dados.nome,
      tipo: dados.tipo,
      posicaoPadrao: dados.posicaoPadrao,
      convidanteId: dados.convidante?.id ?? null,
      origem: dados.origem,
      apelidos,
      contatos: temContato ? contatos : null,
      confirmar,
    };
    try {
      await cadastro.mutateAsync({ dados: pedido, foto });
      setConfirmarNome(false);
      await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_JOGADORES });
      const estado: EstadoDaLista = { mensagem: T.jogadorCadastrado };
      await navegar("/jogadores", { state: estado });
    } catch (erro) {
      setConfirmarNome(false);
      if (codigoDoErro(erro) === "confirmacao_necessaria") {
        setConfirmarNome(true);
        return;
      }
      const deCampo = errosDeCampo(erro);
      if (deCampo !== null) {
        setErros(deCampo);
        setMensagemDeErro(T.camposInvalidos);
      } else {
        setMensagemDeErro(T.falhaAoSalvar);
      }
      requestAnimationFrame(() => alerta.current?.focus());
    }
  }

  function adicionarApelido(): void {
    const texto = novoApelido.trim();
    if (texto === "") return;
    const chave = chaveDeNome(texto);
    if (chave === "" || apelidos.some((apelido) => chaveDeNome(apelido) === chave)) {
      setErroApelido(T.apelidoRepetido);
      return;
    }
    setApelidos([...apelidos, texto]);
    setNovoApelido("");
    setErroApelido(null);
  }

  const erroDoApelido = erroApelido ?? erros.apelido ?? null;

  return (
    <>
      <p className="pequeno">
        <Link to="/jogadores">{T.jogadores}</Link> ›
      </p>
      <div className="cabecalho">
        <h1>{T.novoJogador}</h1>
      </div>
      <div className="grade-2">
        <form
          className="cartao"
          noValidate
          onSubmit={(evento: SyntheticEvent<HTMLFormElement>) => {
            evento.preventDefault();
            void salvar(false);
          }}
        >
          <h2>{T.dados}</h2>
          {mensagemDeErro !== null && (
            <div className="msg erro" role="alert" tabIndex={-1} ref={alerta}>
              {mensagemDeErro}
            </div>
          )}
          <CamposDeDados
            cadastro
            valores={dados}
            aoMudar={setDados}
            erroNome={erros.nome}
            erroConvidante={erros.convidante}
            erroOrigem={erros.origem}
          />
          <CampoDeArquivo
            rotulo={T.foto}
            ajuda={erros.foto === undefined ? T.ajudaFotoCadastro : T.ajudaFotoCadastroErro}
            erro={erros.foto ?? null}
            aoEscolher={setFoto}
          />
          <fieldset>
            <legend>{T.contatos}</legend>
            <p className="ajuda pequeno fraco">{T.todosOpcionais}</p>
            {CAMPOS_DE_CONTATO.map((campo) => (
              <CampoDeTexto
                key={campo}
                rotulo={ROTULOS_DE_CONTATO[campo]}
                tipo={TIPO_DO_CAMPO_DE_CONTATO[campo]}
                valor={contatos[campo]}
                erro={erros.contatos[campo]}
                aoMudar={(valor) => {
                  setContatos({ ...contatos, [campo]: valor });
                }}
              />
            ))}
          </fieldset>
          <div className="acoes">
            <button className="btn" type="submit" disabled={cadastro.isPending}>
              {cadastro.isPending ? (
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
        </form>
        <section className="cartao">
          <h2>{T.apelidos}</h2>
          {apelidos.length === 0 ? (
            <p className="fraco">{T.nenhumApelido}</p>
          ) : (
            <table>
              <thead>
                <tr>
                  <th scope="col">{T.apelido}</th>
                  <th scope="col">{T.origem}</th>
                  <th scope="col">
                    <span className="so-leitor">{T.acoes}</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {apelidos.map((apelido) => (
                  <tr key={apelido}>
                    <td>{apelido}</td>
                    <td>{textoDaOrigem("cadastro")}</td>
                    <td className="valor">
                      <button
                        className="btn link peq"
                        type="button"
                        onClick={() => {
                          setApelidos(apelidos.filter((a) => a !== apelido));
                        }}
                      >
                        {T.remover}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
          <form
            className="linha-campos"
            style={{ alignItems: "flex-end", marginTop: "12px" }}
            onSubmit={(evento) => {
              evento.preventDefault();
              adicionarApelido();
            }}
          >
            <div
              className={erroDoApelido === null ? "campo" : "campo erro"}
              style={{ marginBottom: 0 }}
            >
              <label htmlFor={idApelido}>{T.novoApelido}</label>
              <input
                id={idApelido}
                value={novoApelido}
                aria-invalid={erroDoApelido === null ? undefined : true}
                aria-describedby={erroDoApelido === null ? undefined : idErroApelido}
                onChange={(evento) => {
                  setNovoApelido(evento.target.value);
                }}
              />
              {erroDoApelido !== null && (
                <span className="msg-campo" id={idErroApelido}>
                  {erroDoApelido}
                </span>
              )}
            </div>
            <button className="btn sec" type="submit">
              {T.adicionar}
            </button>
          </form>
        </section>
      </div>
      {confirmarNome && (
        <Dialogo
          alerta={false}
          titulo={T.tituloNomeRepetido}
          texto={T.nomeRepetido(dados.nome.trim())}
          cancelar={T.voltar}
          confirmar={T.cadastrar}
          ocupado={cadastro.isPending}
          aoCancelar={() => {
            setConfirmarNome(false);
          }}
          aoConfirmar={() => {
            void salvar(true);
          }}
        />
      )}
    </>
  );
}
