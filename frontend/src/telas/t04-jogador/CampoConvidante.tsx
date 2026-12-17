// "Convidado por" de T-04: busca entre os jogadores (RN-07). A busca usa a lista de CT-API-04.
import { useQuery } from "@tanstack/react-query";
import { useDeferredValue, useId, useState } from "react";
import { CHAVE_JOGADORES, listarJogadores, type Referencia } from "../../api/jogadores.ts";
import { TEXTOS_JOGADOR as T } from "./textos.ts";

interface Propriedades {
  convidante: Referencia | null;
  aoEscolher: (convidante: Referencia | null) => void;
  ajuda: string;
  erro?: string | undefined;
  placeholder?: string;
}

const LIMITE_DE_OPCOES = 8;

export function CampoConvidante({
  convidante,
  aoEscolher,
  ajuda,
  erro,
  placeholder,
}: Propriedades) {
  const id = useId();
  const idLista = `${id}-lista`;
  const idErro = `${id}-erro`;
  const idAjuda = `${id}-ajuda`;
  const [texto, setTexto] = useState(convidante?.nome ?? "");
  const [aberto, setAberto] = useState(false);
  const busca = useDeferredValue(texto.trim());
  const filtro = { busca, situacao: "todos" as const, comBeneficio: false };
  const opcoes = useQuery({
    queryKey: [...CHAVE_JOGADORES, filtro],
    queryFn: () => listarJogadores(filtro),
    enabled: aberto && busca !== "",
  });
  const lista = aberto && busca !== "" ? (opcoes.data ?? []).slice(0, LIMITE_DE_OPCOES) : [];
  const temErro = erro !== undefined;

  return (
    <div className={temErro ? "campo erro" : "campo"}>
      <label htmlFor={id}>{T.convidadoPor}</label>
      <input
        id={id}
        type="search"
        role="combobox"
        autoComplete="off"
        placeholder={placeholder}
        value={texto}
        aria-expanded={lista.length > 0}
        aria-controls={idLista}
        aria-autocomplete="list"
        aria-invalid={temErro ? true : undefined}
        aria-describedby={temErro ? `${idErro} ${idAjuda}` : idAjuda}
        onChange={(evento) => {
          const novo = evento.target.value;
          setTexto(novo);
          setAberto(true);
          if (convidante !== null && novo !== convidante.nome) {
            aoEscolher(null);
          }
        }}
        onKeyDown={(evento) => {
          if (evento.key === "Escape") setAberto(false);
        }}
      />
      {lista.length > 0 && (
        <ul id={idLista} role="listbox" className="lista-opcoes" aria-label={T.convidadoPor}>
          {lista.map((jogador) => (
            <li
              key={jogador.id}
              role="option"
              aria-selected={convidante?.id === jogador.id}
              tabIndex={-1}
              onMouseDown={(evento) => {
                evento.preventDefault();
              }}
              onClick={() => {
                aoEscolher({ id: jogador.id, nome: jogador.nome });
                setTexto(jogador.nome);
                setAberto(false);
              }}
              onKeyDown={(evento) => {
                if (evento.key === "Enter" || evento.key === " ") {
                  evento.preventDefault();
                  aoEscolher({ id: jogador.id, nome: jogador.nome });
                  setTexto(jogador.nome);
                  setAberto(false);
                }
              }}
            >
              {jogador.nome}
            </li>
          ))}
        </ul>
      )}
      {temErro && (
        <span className="msg-campo" id={idErro}>
          {erro}
        </span>
      )}
      <span className="ajuda" id={idAjuda}>
        {ajuda}
      </span>
    </div>
  );
}
