// Cartão Apelidos de T-04 em edição (UC-02 A2, E3; RN-08; CA-08, CA-09): cada apelido com a origem; adicionar e
// remover gravam na hora (CT-API-08, CT-API-09).
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useId, useState } from "react";
import {
  CHAVE_JOGADORES,
  adicionarApelido,
  chaveDoJogador,
  removerApelido,
  type Aviso,
  type Jogador,
} from "../../api/jogadores.ts";
import { codigoDoErro } from "./erros.ts";
import { TEXTOS_JOGADOR as T, textoDaOrigem } from "./textos.ts";

export function CartaoApelidos({ jogador }: { jogador: Jogador }) {
  const clienteDeConsultas = useQueryClient();
  const idCampo = useId();
  const idErro = useId();
  const [texto, setTexto] = useState("");
  const [erro, setErro] = useState<string | null>(null);
  const [avisos, setAvisos] = useState<Aviso[]>([]);
  const [falha, setFalha] = useState(false);

  const adicao = useMutation({
    mutationFn: (novo: string) => adicionarApelido(jogador.id, novo),
  });
  const remocao = useMutation({
    mutationFn: (apelidoId: number) => removerApelido(jogador.id, apelidoId),
  });

  function atualizar(mudar: (atual: Jogador) => Jogador): void {
    clienteDeConsultas.setQueryData<Jogador>(chaveDoJogador(jogador.id), (atual) =>
      atual === undefined ? atual : mudar(atual),
    );
    void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_JOGADORES });
  }

  async function adicionar(): Promise<void> {
    const novo = texto.trim();
    if (novo === "") return;
    setErro(null);
    setAvisos([]);
    setFalha(false);
    try {
      const resposta = await adicao.mutateAsync(novo);
      atualizar((atual) => ({ ...atual, apelidos: [...atual.apelidos, resposta.apelido] }));
      setTexto("");
      setAvisos(resposta.avisos);
    } catch (falhou) {
      if (codigoDoErro(falhou) === "apelido_repetido") {
        setErro(T.apelidoRepetido);
      } else {
        setFalha(true);
      }
    }
  }

  async function remover(apelidoId: number): Promise<void> {
    setFalha(false);
    try {
      await remocao.mutateAsync(apelidoId);
      atualizar((atual) => ({
        ...atual,
        apelidos: atual.apelidos.filter((a) => a.id !== apelidoId),
      }));
    } catch {
      setFalha(true);
    }
  }

  return (
    <section className="cartao">
      <h2>{T.apelidos}</h2>
      {falha && (
        <div className="msg erro" role="alert">
          {T.falhaAoSalvar}
        </div>
      )}
      {jogador.apelidos.length === 0 ? (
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
            {jogador.apelidos.map((apelido) => (
              <tr key={apelido.id}>
                <td>{apelido.texto}</td>
                <td>{textoDaOrigem(apelido.origem)}</td>
                <td className="valor">
                  <button
                    className="btn link peq"
                    type="button"
                    disabled={remocao.isPending}
                    onClick={() => {
                      void remover(apelido.id);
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
      {avisos.map((aviso) => (
        <div
          key={aviso.outroJogador.id}
          className="msg aviso"
          role="status"
          style={{ marginTop: "12px" }}
        >
          {T.apelidoDeOutro(aviso.texto, aviso.outroJogador.nome)}
        </div>
      ))}
      <form
        className="linha-campos"
        style={{ marginTop: "12px", alignItems: "flex-end" }}
        onSubmit={(evento) => {
          evento.preventDefault();
          void adicionar();
        }}
      >
        <div className={erro === null ? "campo" : "campo erro"} style={{ marginBottom: 0 }}>
          <label htmlFor={idCampo}>{T.novoApelido}</label>
          <input
            id={idCampo}
            value={texto}
            aria-invalid={erro === null ? undefined : true}
            aria-describedby={erro === null ? undefined : idErro}
            onChange={(evento) => {
              setTexto(evento.target.value);
            }}
          />
          {erro !== null && (
            <span className="msg-campo" id={idErro}>
              {erro}
            </span>
          )}
        </div>
        <button className="btn sec" type="submit" disabled={adicao.isPending}>
          {T.adicionar}
        </button>
      </form>
    </section>
  );
}
