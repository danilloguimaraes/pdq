// Galeria de T-05b (UC-03 A3, A5, A6; RN-80; CA-131, CA-133): foto em destaque com legenda e "foto n de N",
// miniaturas na ordem de adição (cada uma é botão que põe a foto em destaque) e "Remover" sob cada miniatura.
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useId, useState } from "react";
import {
  CHAVE_LOCAIS,
  chaveDoLocal,
  removerFotoDoLocal,
  type FotoDoLocal,
  type Local,
} from "../../api/locais.ts";
import { Dialogo } from "../../componentes/Dialogo.tsx";
import { TEXTOS_LOCAL as T } from "../t05-locais/textos.ts";
import { EnvioDeFotos } from "./EnvioDeFotos.tsx";

interface Mensagem {
  erro: boolean;
  texto: string;
}

export function Galeria({
  local,
  aoMensagem,
}: {
  local: Local;
  aoMensagem: (mensagem: Mensagem | null) => void;
}) {
  const clienteDeConsultas = useQueryClient();
  const idTitulo = useId();
  const [destaqueId, setDestaqueId] = useState<number | null>(null);
  const [enviando, setEnviando] = useState(false);
  const [removendo, setRemovendo] = useState<FotoDoLocal | null>(null);
  const remocao = useMutation({
    mutationFn: (fotoId: number) => removerFotoDoLocal(local.id, fotoId),
  });

  const total = local.fotos.length;
  const destaque = local.fotos.find((foto) => foto.id === destaqueId) ?? local.fotos[0] ?? null;

  async function remover(foto: FotoDoLocal): Promise<void> {
    aoMensagem(null);
    try {
      await remocao.mutateAsync(foto.id);
      setRemovendo(null);
      await clienteDeConsultas.invalidateQueries({ queryKey: chaveDoLocal(local.id) });
      void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_LOCAIS });
      aoMensagem({ erro: false, texto: T.fotoRemovida });
    } catch {
      setRemovendo(null);
      aoMensagem({ erro: true, texto: T.falhaAoRemover });
    }
  }

  if (enviando) {
    return (
      <EnvioDeFotos
        local={local}
        aoCancelar={() => {
          setEnviando(false);
        }}
        aoEnviar={(adicionadas) => {
          setEnviando(false);
          aoMensagem({ erro: false, texto: T.fotosAdicionadas(adicionadas) });
        }}
      />
    );
  }

  const botaoAdicionar = (
    <button
      className="btn sec peq"
      type="button"
      onClick={() => {
        aoMensagem(null);
        setEnviando(true);
      }}
    >
      {T.adicionarFotos}
    </button>
  );

  if (destaque === null) {
    return (
      <section className="cartao" aria-labelledby={idTitulo}>
        <h2 id={idTitulo}>{T.fotos}</h2>
        <div className="vazio">
          <p>{T.semFotos}</p>
          {botaoAdicionar}
        </div>
      </section>
    );
  }

  return (
    <section className="cartao galeria" aria-labelledby={idTitulo}>
      <div className="cabecalho" style={{ marginBottom: "8px" }}>
        <h2 id={idTitulo} style={{ margin: 0 }}>
          {T.fotosComTotal(total)}
        </h2>
        {botaoAdicionar}
      </div>
      <figure className="principal">
        <img src={destaque.url} alt={destaque.textoAlternativo} />
        <figcaption>
          {destaque.legenda !== null && `${destaque.legenda} · `}
          {T.fotoNDeTotal(destaque.posicao, total)}
        </figcaption>
      </figure>
      <ul className="miniaturas" aria-label={T.miniaturas}>
        {local.fotos.map((foto) => {
          const atual = foto.id === destaque.id;
          return (
            <li key={foto.id}>
              <button
                className="mini"
                type="button"
                aria-current={atual ? "true" : undefined}
                onClick={() => {
                  setDestaqueId(foto.id);
                }}
              >
                <img src={foto.miniaturaUrl} alt={foto.textoAlternativo} />
              </button>
              {atual && <span className="marca-atual">{T.emDestaque}</span>}
              <button
                className="btn link peq"
                type="button"
                onClick={() => {
                  aoMensagem(null);
                  setRemovendo(foto);
                }}
              >
                {T.remover}
                <span className="so-leitor">{T.removerFotoN(foto.posicao)}</span>
              </button>
            </li>
          );
        })}
      </ul>
      {removendo !== null && (
        <Dialogo
          titulo={T.tituloRemoverFoto}
          texto={T.confirmarRemoverFoto(
            removendo.legenda ?? removendo.textoAlternativo,
            local.nome,
          )}
          confirmar={T.removerFoto}
          cancelar={T.cancelar}
          textoOcupado={T.removendo}
          ocupado={remocao.isPending}
          perigo
          aoConfirmar={() => {
            void remover(removendo);
          }}
          aoCancelar={() => {
            setRemovendo(null);
          }}
        />
      )}
    </section>
  );
}
