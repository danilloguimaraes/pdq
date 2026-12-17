// T-05b Local (UC-03 A3 a A6, E1, E3 a E6; protótipo t05b-local.html): perfil do local com galeria, endereço,
// contatos e observações. "Editar" troca a consulta pelo formulário; fotos são geridas na galeria.
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Link, useParams } from "react-router";
import { chaveDoLocal, verLocal } from "../../api/locais.ts";
import { TEXTOS_LOCAIS, TEXTOS_LOCAL as T } from "../t05-locais/textos.ts";
import { CartaoContatos, CartaoEndereco, CartaoObservacoes } from "./CartoesDoPerfil.tsx";
import { FormularioDoPerfil } from "./FormularioDoPerfil.tsx";
import { Galeria } from "./Galeria.tsx";

interface Mensagem {
  erro: boolean;
  texto: string;
}

function Trilha() {
  return (
    <p className="pequeno">
      {TEXTOS_LOCAIS.configuracoes} › <Link to="/configuracoes/locais">{TEXTOS_LOCAIS.titulo}</Link>{" "}
      ›
    </p>
  );
}

export function TelaLocal() {
  const { id: textoDoId } = useParams();
  const id = Number(textoDoId);
  const [editando, setEditando] = useState(false);
  const [mensagem, setMensagem] = useState<Mensagem | null>(null);

  const consulta = useQuery({
    queryKey: chaveDoLocal(id),
    queryFn: () => verLocal(id),
    enabled: Number.isInteger(id) && id > 0,
  });

  if (consulta.isError || !Number.isInteger(id) || id <= 0) {
    return (
      <>
        <Trilha />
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
        <p>
          <Link to="/configuracoes/locais">{T.voltarParaLocais}</Link>
        </p>
      </>
    );
  }

  if (consulta.isPending) {
    return (
      <>
        <Trilha />
        <div className="grade-2" aria-busy="true">
          <div className="cartao">
            <span className="esqueleto" style={{ height: "180px", width: "100%" }}></span>
            <span className="esqueleto" style={{ width: "60%" }}></span>
          </div>
          <div className="cartao">
            <span className="esqueleto" style={{ width: "70%" }}></span>
            <span className="esqueleto" style={{ width: "50%" }}></span>
            <span className="esqueleto" style={{ width: "80%" }}></span>
          </div>
        </div>
      </>
    );
  }

  const local = consulta.data;

  return (
    <>
      <Trilha />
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
      <div className="cabecalho">
        <div>
          <h1>{local.nome}</h1>
          <p className="sub">{T.jogosNoLocal(local.jogos)}</p>
        </div>
        {!editando && (
          <button
            className="btn"
            type="button"
            onClick={() => {
              setMensagem(null);
              setEditando(true);
            }}
          >
            {T.editar}
          </button>
        )}
      </div>
      {editando ? (
        <FormularioDoPerfil
          local={local}
          aoCancelar={() => {
            setEditando(false);
          }}
          aoSalvar={() => {
            setEditando(false);
            setMensagem({ erro: false, texto: T.alteracoesSalvas });
          }}
        />
      ) : (
        <div className="grade-2">
          <Galeria local={local} aoMensagem={setMensagem} />
          <div>
            <CartaoEndereco local={local} />
            <CartaoContatos local={local} />
            <CartaoObservacoes local={local} />
          </div>
        </div>
      )}
    </>
  );
}
