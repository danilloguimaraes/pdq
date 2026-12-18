// Campos do cartão Dados de T-04 (cadastro e edição): nome, tipo, posição padrão, convidante (RN-04 a RN-07) e origem.
import { useId } from "react";
import type { Posicao, Referencia, TipoDeJogador } from "../../api/jogadores.ts";
import { CampoDeTexto } from "../../componentes/CampoDeTexto.tsx";
import { CampoConvidante } from "./CampoConvidante.tsx";
import { TEXTOS_JOGADOR as T } from "./textos.ts";

export interface ValoresDosDados {
  nome: string;
  tipo: TipoDeJogador;
  posicaoPadrao: Posicao | null;
  convidante: Referencia | null;
  /** Texto livre e opcional; vazio = sem origem. */
  origem: string;
}

interface Propriedades {
  valores: ValoresDosDados;
  aoMudar: (valores: ValoresDosDados) => void;
  erroNome?: string | undefined;
  erroConvidante?: string | undefined;
  erroOrigem?: string | undefined;
  cadastro: boolean;
}

export function CamposDeDados({
  valores,
  aoMudar,
  erroNome,
  erroConvidante,
  erroOrigem,
  cadastro,
}: Propriedades) {
  const idPosicao = useId();
  const idAjudaPosicao = useId();
  const nomeDoGrupo = useId();
  return (
    <>
      <CampoDeTexto
        rotulo={T.nome}
        valor={valores.nome}
        erro={erroNome}
        autoFocus={cadastro}
        aoMudar={(nome) => {
          aoMudar({ ...valores, nome });
        }}
      />
      <fieldset>
        <legend>{T.tipo}</legend>
        {(["avulso", "mensalista"] as const).map((tipo) => (
          <label className="opcao" key={tipo}>
            <input
              type="radio"
              name={nomeDoGrupo}
              checked={valores.tipo === tipo}
              onChange={() => {
                aoMudar({ ...valores, tipo });
              }}
            />{" "}
            {tipo === "avulso" ? T.avulso : T.mensalista}
          </label>
        ))}
      </fieldset>
      <div className="campo">
        <label htmlFor={idPosicao}>{T.posicaoPadrao}</label>
        <select
          id={idPosicao}
          value={valores.posicaoPadrao ?? ""}
          aria-describedby={cadastro ? undefined : idAjudaPosicao}
          onChange={(evento) => {
            const valor = evento.target.value;
            aoMudar({
              ...valores,
              posicaoPadrao: valor === "goleiro" || valor === "linha" ? valor : null,
            });
          }}
        >
          <option value="">{T.naoInformada}</option>
          <option value="linha">{T.linha}</option>
          <option value="goleiro">{T.goleiro}</option>
        </select>
        {!cadastro && (
          <span className="ajuda" id={idAjudaPosicao}>
            {T.ajudaPosicao}
          </span>
        )}
      </div>
      <CampoConvidante
        convidante={valores.convidante}
        ajuda={cadastro ? T.ajudaConvidanteCadastro : T.ajudaConvidanteEdicao}
        {...(cadastro ? { placeholder: T.buscarJogador } : {})}
        erro={erroConvidante}
        aoEscolher={(convidante) => {
          aoMudar({ ...valores, convidante });
        }}
      />
      <CampoDeTexto
        rotulo={T.origemDoJogador}
        valor={valores.origem}
        ajuda={T.ajudaOrigem}
        erro={erroOrigem}
        aoMudar={(origem) => {
          aoMudar({ ...valores, origem });
        }}
      />
    </>
  );
}
