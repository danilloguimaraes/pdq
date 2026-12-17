// Bloco "Pendências" de T-02 (05-ux, T-02; protótipo t02-inicio.html): número de pendências abertas (CT-API-31,
// contagem), com a própria chamada para que a falha não derrube os outros blocos.
import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router";
import { buscarContagem, CHAVE_CONTAGEM } from "../../api/pendencias.ts";
import { TEXTOS_PENDENCIAS as T } from "./textos.ts";

export function BlocoDePendencias() {
  const consulta = useQuery({ queryKey: CHAVE_CONTAGEM, queryFn: buscarContagem });

  let conteudo;
  if (consulta.isPending) {
    conteudo = (
      <span className="esqueleto" style={{ width: "20%", height: "28px" }} aria-busy="true"></span>
    );
  } else if (consulta.isError) {
    conteudo = <p className="fraco">{T.inicioErro}</p>;
  } else if (consulta.data.abertas === 0) {
    conteudo = <p className="fraco">{T.vazio}</p>;
  } else {
    conteudo = (
      <>
        <p className="numero-grande">{consulta.data.abertas}</p>
        <p className="fraco">{T.inicioAbertas}</p>
      </>
    );
  }

  return (
    <section className="cartao" aria-labelledby="inicio-pendencias">
      <h2 id="inicio-pendencias">
        {T.inicioTitulo}{" "}
        <Link className="btn link" to="/pendencias">
          {T.inicioVer}
        </Link>
      </h2>
      {conteudo}
    </section>
  );
}
