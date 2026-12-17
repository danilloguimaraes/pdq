// Cartão Contatos de T-04 (UC-02 A9, E6; RN-78; CA-126 a CA-128). Cada contato preenchido vira link montado pelo
// servidor; contato vazio não aparece. "Editar contatos" troca o cartão pelo formulário.
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useEffect, useId, useRef, useState } from "react";
import {
  CAMPOS_DE_CONTATO,
  CHAVE_JOGADORES,
  chaveDoJogador,
  definirContatos,
  type ContatosNaTela,
  type Jogador,
  type TextosDeContatos,
} from "../../api/jogadores.ts";
import { CampoDeTexto } from "../../componentes/CampoDeTexto.tsx";
import { errosDeContatos } from "./erros.ts";
import {
  AJUDAS_DE_CONTATO,
  CONTATO_EXTERNO,
  ROTULOS_DE_CONTATO,
  TEXTOS_JOGADOR as T,
  TIPO_DO_CAMPO_DE_CONTATO,
} from "./textos.ts";

function textosAtuais(contatos: ContatosNaTela): TextosDeContatos {
  return {
    telefone: contatos.telefone?.exibicao ?? "",
    email: contatos.email?.exibicao ?? "",
    whatsapp: contatos.whatsapp?.exibicao ?? "",
    instagram: contatos.instagram?.exibicao ?? "",
    linkedin: contatos.linkedin?.exibicao ?? "",
    facebook: contatos.facebook?.exibicao ?? "",
  };
}

export function CartaoContatos({ jogador }: { jogador: Jogador }) {
  const clienteDeConsultas = useQueryClient();
  const idTitulo = useId();
  const [editando, setEditando] = useState(false);
  const [valores, setValores] = useState<TextosDeContatos>(() => textosAtuais(jogador.contatos));
  const [erros, setErros] = useState<Partial<Record<keyof TextosDeContatos, string>>>({});
  const [mensagem, setMensagem] = useState<{ erro: boolean; texto: string } | null>(null);
  const primeiroCampo = useRef<HTMLInputElement>(null);
  const alerta = useRef<HTMLDivElement>(null);
  const botaoEditar = useRef<HTMLButtonElement>(null);
  const voltarFoco = useRef(false);

  const gravacao = useMutation({
    mutationFn: (textos: TextosDeContatos) => definirContatos(jogador.id, textos),
  });

  useEffect(() => {
    if (editando) {
      primeiroCampo.current?.focus();
    } else if (voltarFoco.current) {
      voltarFoco.current = false;
      botaoEditar.current?.focus();
    }
  }, [editando]);

  const preenchidos = CAMPOS_DE_CONTATO.filter((campo) => jogador.contatos[campo] !== null);

  async function salvar(): Promise<void> {
    setErros({});
    setMensagem(null);
    try {
      const resposta = await gravacao.mutateAsync(valores);
      clienteDeConsultas.setQueryData<Jogador>(chaveDoJogador(jogador.id), (atual) =>
        atual === undefined ? atual : { ...atual, contatos: resposta.contatos },
      );
      void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_JOGADORES });
      voltarFoco.current = true;
      setEditando(false);
      setMensagem({ erro: false, texto: T.contatosSalvos });
    } catch (erro) {
      const deCampo = errosDeContatos(erro);
      setErros(deCampo ?? {});
      setMensagem({ erro: true, texto: deCampo === null ? T.falhaAoSalvar : T.camposInvalidos });
      requestAnimationFrame(() => alerta.current?.focus());
    }
  }

  if (editando) {
    return (
      <form
        className="cartao"
        aria-labelledby={idTitulo}
        noValidate
        onSubmit={(evento) => {
          evento.preventDefault();
          void salvar();
        }}
      >
        <h2 id={idTitulo}>{T.contatos}</h2>
        {mensagem?.erro === true && (
          <div className="msg erro" role="alert" tabIndex={-1} ref={alerta}>
            {mensagem.texto}
          </div>
        )}
        <p className="fraco pequeno">{T.notaContatos}</p>
        {CAMPOS_DE_CONTATO.map((campo, indice) => (
          <CampoDeTexto
            key={campo}
            rotulo={ROTULOS_DE_CONTATO[campo]}
            tipo={TIPO_DO_CAMPO_DE_CONTATO[campo]}
            valor={valores[campo]}
            ajuda={AJUDAS_DE_CONTATO[campo]}
            erro={erros[campo]}
            {...(campo === "telefone" ? { autoComplete: "tel" } : {})}
            {...(campo === "email" ? { autoComplete: "email" } : {})}
            {...(indice === 0 ? { refCampo: primeiroCampo } : {})}
            aoMudar={(valor) => {
              setValores({ ...valores, [campo]: valor });
            }}
          />
        ))}
        <div className="acoes">
          <button className="btn" type="submit" disabled={gravacao.isPending}>
            {gravacao.isPending ? (
              <>
                <span className="giro" aria-hidden="true"></span> {T.salvando}
              </>
            ) : (
              T.salvarContatos
            )}
          </button>
          <button
            className="btn link"
            type="button"
            disabled={gravacao.isPending}
            onClick={() => {
              voltarFoco.current = true;
              setErros({});
              setMensagem(null);
              setEditando(false);
            }}
          >
            {T.cancelar}
          </button>
        </div>
      </form>
    );
  }

  const abrir = (
    <button
      ref={botaoEditar}
      className="btn sec peq"
      type="button"
      onClick={() => {
        setValores(textosAtuais(jogador.contatos));
        setErros({});
        setMensagem(null);
        setEditando(true);
      }}
    >
      {preenchidos.length === 0 ? T.adicionarContatos : T.editarContatos}
    </button>
  );

  return (
    <section className="cartao" aria-labelledby={idTitulo}>
      {mensagem?.erro === false && (
        <div className="msg sucesso" role="status">
          {mensagem.texto}
        </div>
      )}
      {preenchidos.length === 0 ? (
        <>
          <h2 id={idTitulo}>{T.contatos}</h2>
          <div className="vazio" style={{ padding: "16px" }}>
            <p>{T.semContatos}</p>
            {abrir}
          </div>
        </>
      ) : (
        <>
          <div className="cabecalho" style={{ marginBottom: "8px" }}>
            <h2 id={idTitulo} style={{ margin: 0 }}>
              {T.contatos}
            </h2>
            {abrir}
          </div>
          <dl className="contatos">
            {preenchidos.map((campo) => {
              const contato = jogador.contatos[campo];
              if (contato === null) return null;
              const externo = CONTATO_EXTERNO[campo];
              return (
                <div key={campo} style={{ display: "contents" }}>
                  <dt>{ROTULOS_DE_CONTATO[campo]}</dt>
                  <dd>
                    {externo ? (
                      <a href={contato.link} target="_blank" rel="noopener noreferrer">
                        {contato.exibicao}
                        <span className="so-leitor">{T.abreEmNovaAba}</span>
                      </a>
                    ) : (
                      <a href={contato.link}>{contato.exibicao}</a>
                    )}
                  </dd>
                </div>
              );
            })}
          </dl>
        </>
      )}
    </section>
  );
}
