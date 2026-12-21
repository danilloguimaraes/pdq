// Início por perfil (RBAC): quem opera o dia a dia vê T-02; os demais papéis veem só o que são.
import { TelaInicio } from "../telas/t02-inicio/TelaInicio.tsx";
import { usePermissao, useSessao } from "./sessao.ts";

const T = {
  titulo: "Início",
  ola: "Você entrou como",
  papeis: "Seus papéis",
  semPapel: "Você ainda não tem papel no PDQ. Peça ao administrador.",
  nomes: {
    administrador: "Administrador",
    organizador: "Organizador",
    atleta: "Atleta",
    administrador_de_locais: "Administrador de locais",
  } as Record<string, string>,
} as const;

export function Inicio() {
  const operaOJogo = usePermissao("COBRANCAS_CONSULTAR");
  const sessao = useSessao();
  if (operaOJogo) {
    return <TelaInicio />;
  }
  const dados = sessao.data;
  return (
    <>
      <div className="cabecalho">
        <h1>{T.titulo}</h1>
      </div>
      {dados !== undefined && (
        <div className="cartao" style={{ maxWidth: "720px" }}>
          <p>
            {T.ola} <strong>{dados.nome ?? dados.email}</strong>.
          </p>
          {dados.papeis.length === 0 ? (
            <p className="fraco">{T.semPapel}</p>
          ) : (
            <p>
              {T.papeis}: {dados.papeis.map((papel) => T.nomes[papel] ?? papel).join(", ")}.
            </p>
          )}
        </div>
      )}
    </>
  );
}
