// Cartões de consulta de T-05b: Endereço (com "Abrir no mapa"), Contatos e Observações (UC-03 A3; RN-79; CA-129,
// CA-130). Links de contato e de mapa vêm prontos do servidor; a tela nunca monta link.
import { useId } from "react";
import { CAMPOS_DE_CONTATO_DO_LOCAL, type Local } from "../../api/locais.ts";
import {
  CONTATO_DO_LOCAL_EXTERNO,
  ROTULOS_DE_CONTATO_DO_LOCAL,
  TEXTOS_LOCAL as T,
} from "../t05-locais/textos.ts";

function Linhas({ texto }: { texto: string }) {
  const linhas = texto.split(/\r?\n/);
  return (
    <>
      {linhas.map((linha, indice) => (
        <span key={indice}>
          {indice > 0 && <br />}
          {linha}
        </span>
      ))}
    </>
  );
}

export function CartaoEndereco({ local }: { local: Local }) {
  const idTitulo = useId();
  return (
    <section className="cartao" aria-labelledby={idTitulo}>
      <h2 id={idTitulo}>{T.endereco}</h2>
      {local.endereco === null ? (
        <p className="fraco">{T.semEndereco}</p>
      ) : (
        <>
          <address style={{ fontStyle: "normal" }}>
            {local.endereco.includes("\n") ? <Linhas texto={local.endereco} /> : local.endereco}
          </address>
          {local.linkMapa !== null && (
            <p style={{ marginTop: "8px" }}>
              <a href={local.linkMapa} target="_blank" rel="noopener noreferrer">
                {T.abrirNoMapa}
                <span className="so-leitor">{T.abreEmNovaAba}</span>
              </a>
            </p>
          )}
        </>
      )}
    </section>
  );
}

export function CartaoContatos({ local }: { local: Local }) {
  const idTitulo = useId();
  const preenchidos = CAMPOS_DE_CONTATO_DO_LOCAL.filter((campo) => local.contatos[campo] !== null);
  return (
    <section className="cartao" aria-labelledby={idTitulo}>
      <h2 id={idTitulo}>{T.contatos}</h2>
      {preenchidos.length === 0 ? (
        <p className="fraco">{T.semContatos}</p>
      ) : (
        <dl className="contatos">
          {preenchidos.map((campo) => {
            const contato = local.contatos[campo];
            if (contato === null) return null;
            return (
              <div key={campo} style={{ display: "contents" }}>
                <dt>{ROTULOS_DE_CONTATO_DO_LOCAL[campo]}</dt>
                <dd>
                  {CONTATO_DO_LOCAL_EXTERNO[campo] ? (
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
      )}
    </section>
  );
}

export function CartaoObservacoes({ local }: { local: Local }) {
  const idTitulo = useId();
  return (
    <section className="cartao" aria-labelledby={idTitulo}>
      <h2 id={idTitulo}>{T.observacoes}</h2>
      {local.observacoes === null ? (
        <p className="fraco">{T.semObservacoes}</p>
      ) : (
        local.observacoes
          .split(/\r?\n/)
          .filter((linha) => linha.trim() !== "")
          .map((linha, indice) => <p key={indice}>{linha}</p>)
      )}
    </section>
  );
}
